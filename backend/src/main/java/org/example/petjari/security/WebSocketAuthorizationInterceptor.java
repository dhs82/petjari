package org.example.petjari.security;

import java.security.Principal;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.example.petjari.repository.ChatRepository;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** STOMP 연결 JWT 인증과 사용자별 토픽 구독 인가를 서버 경계에서 강제한다. */
@Component
@RequiredArgsConstructor
public class WebSocketAuthorizationInterceptor implements ChannelInterceptor {

  private static final String BEARER_PREFIX = "Bearer ";
  private static final Pattern NOTIFY_DESTINATION = Pattern.compile("^/topic/notify\\.(\\d+)$");
  private static final Pattern CHAT_DESTINATION = Pattern.compile("^/topic/chat\\.(\\d+)$");

  private final JwtTokenProvider jwtTokenProvider;
  private final UserDetailsService userDetailsService;
  private final ChatRepository chatRepository;

  @Override
  public Message<?> preSend(Message<?> message, MessageChannel channel) {
    StompHeaderAccessor accessor =
        MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
    if (accessor == null || accessor.getCommand() == null) {
      return message;
    }
    if (StompCommand.CONNECT.equals(accessor.getCommand())) {
      accessor.setUser(authenticate(accessor));
    } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
      authorizeSubscription(accessor);
    }
    return message;
  }

  private Authentication authenticate(StompHeaderAccessor accessor) {
    String header =
        firstNonBlank(
            accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION),
            accessor.getFirstNativeHeader("authorization"));
    if (!StringUtils.hasText(header) || !header.startsWith(BEARER_PREFIX)) {
      throw denied("WebSocket 연결에 Bearer 인증이 필요합니다.");
    }
    String token = header.substring(BEARER_PREFIX.length()).trim();
    if (!StringUtils.hasText(token)) {
      throw denied("WebSocket 연결에 Bearer 인증이 필요합니다.");
    }
    try {
      JwtTokenProvider.JwtUser jwtUser = jwtTokenProvider.parse(token);
      UserDetails userDetails = userDetailsService.loadUserByUsername(jwtUser.id());
      if (!(userDetails instanceof PetjariUserPrincipal) || !userDetails.isEnabled()) {
        throw denied("WebSocket 사용자 정보를 확인할 수 없습니다.");
      }
      return new UsernamePasswordAuthenticationToken(
          userDetails, null, userDetails.getAuthorities());
    } catch (AccessDeniedException e) {
      throw e;
    } catch (RuntimeException e) {
      throw denied("유효하지 않은 WebSocket 인증 정보입니다.");
    }
  }

  private void authorizeSubscription(StompHeaderAccessor accessor) {
    long memberId = authenticatedMemberId(accessor.getUser());
    String destination = accessor.getDestination();
    if (!StringUtils.hasText(destination)) {
      throw denied("구독 대상을 확인할 수 없습니다.");
    }

    Matcher notify = NOTIFY_DESTINATION.matcher(destination);
    if (notify.matches()) {
      if (Long.parseLong(notify.group(1)) != memberId) {
        throw denied("다른 사용자의 알림을 구독할 수 없습니다.");
      }
      return;
    }

    Matcher chat = CHAT_DESTINATION.matcher(destination);
    if (chat.matches()) {
      long roomId = Long.parseLong(chat.group(1));
      Optional<Map<String, Object>> participants = chatRepository.findRoomParticipants(roomId);
      if (participants.isEmpty()
          || (number(participants.get(), "buyer_user_id") != memberId
              && number(participants.get(), "seller_user_id") != memberId)) {
        throw denied("참여 중인 채팅방만 구독할 수 있습니다.");
      }
      return;
    }

    throw denied("허용되지 않은 WebSocket 구독 대상입니다.");
  }

  private long authenticatedMemberId(Principal principal) {
    if (!(principal instanceof Authentication authentication)
        || !(authentication.getPrincipal() instanceof PetjariUserPrincipal user)
        || user.getMemberId() == null) {
      throw denied("인증된 WebSocket 연결에서만 구독할 수 있습니다.");
    }
    return user.getMemberId();
  }

  private long number(Map<String, Object> row, String key) {
    Object value = row.get(key);
    return value instanceof Number number ? number.longValue() : Long.MIN_VALUE;
  }

  private String firstNonBlank(String first, String second) {
    return StringUtils.hasText(first) ? first : second;
  }

  private AccessDeniedException denied(String message) {
    return new AccessDeniedException(message);
  }
}
