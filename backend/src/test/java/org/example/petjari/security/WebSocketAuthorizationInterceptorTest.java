package org.example.petjari.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.example.petjari.model.User;
import org.example.petjari.repository.ChatRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;

class WebSocketAuthorizationInterceptorTest {

  private JwtTokenProvider jwtTokenProvider;
  private UserDetailsService userDetailsService;
  private ChatRepository chatRepository;
  private WebSocketAuthorizationInterceptor interceptor;
  private MessageChannel channel;

  @BeforeEach
  void setUp() {
    jwtTokenProvider = mock(JwtTokenProvider.class);
    userDetailsService = mock(UserDetailsService.class);
    chatRepository = mock(ChatRepository.class);
    interceptor =
        new WebSocketAuthorizationInterceptor(jwtTokenProvider, userDetailsService, chatRepository);
    channel = mock(MessageChannel.class);
  }

  @Test
  void connectRequiresValidBearerTokenAndBindsPersistedUser() {
    PetjariUserPrincipal user = principal(12L, "ws-user@example.com");
    when(jwtTokenProvider.parse("valid-token"))
        .thenReturn(new JwtTokenProvider.JwtUser(user.getUsername(), "웹소켓 회원", List.of("USER")));
    when(userDetailsService.loadUserByUsername(user.getUsername())).thenReturn(user);

    Message<?> connected = interceptor.preSend(connectMessage("Bearer valid-token"), channel);
    StompHeaderAccessor accessor =
        MessageHeaderAccessor.getAccessor(connected, StompHeaderAccessor.class);

    assertThat(accessor).isNotNull();
    assertThat(accessor.getUser()).isInstanceOf(Authentication.class);
    assertThat(((Authentication) accessor.getUser()).getPrincipal()).isSameAs(user);

    assertThatThrownBy(() -> interceptor.preSend(connectMessage(null), channel))
        .isInstanceOf(AccessDeniedException.class)
        .hasMessageContaining("Bearer");
  }

  @Test
  void suspendedAccountCannotConnect() {
    PetjariUserPrincipal user = principal(13L, "suspended-ws@example.com", "SUSPENDED");
    when(jwtTokenProvider.parse("suspended-token"))
        .thenReturn(new JwtTokenProvider.JwtUser(user.getUsername(), "정지 회원", List.of("USER")));
    when(userDetailsService.loadUserByUsername(user.getUsername())).thenReturn(user);

    assertThatThrownBy(() -> interceptor.preSend(connectMessage("Bearer suspended-token"), channel))
        .isInstanceOf(AccessDeniedException.class)
        .hasMessageContaining("사용자 정보를 확인할 수 없습니다");
  }

  @Test
  void notificationSubscriptionIsLimitedToAuthenticatedMember() {
    Authentication authentication = authentication(25L, "notify-user@example.com");

    assertThat(interceptor.preSend(subscribeMessage("/topic/notify.25", authentication), channel))
        .isNotNull();
    assertThatThrownBy(
            () ->
                interceptor.preSend(subscribeMessage("/topic/notify.26", authentication), channel))
        .isInstanceOf(AccessDeniedException.class)
        .hasMessageContaining("다른 사용자");
  }

  @Test
  void chatSubscriptionIsLimitedToRoomParticipants() {
    Authentication participant = authentication(31L, "chat-user@example.com");
    Authentication outsider = authentication(99L, "chat-outsider@example.com");
    when(chatRepository.findRoomParticipants(44L))
        .thenReturn(Optional.of(Map.of("buyer_user_id", 31L, "seller_user_id", 32L)));

    assertThat(interceptor.preSend(subscribeMessage("/topic/chat.44", participant), channel))
        .isNotNull();
    assertThatThrownBy(
            () -> interceptor.preSend(subscribeMessage("/topic/chat.44", outsider), channel))
        .isInstanceOf(AccessDeniedException.class)
        .hasMessageContaining("참여 중인 채팅방");
  }

  @Test
  void unknownTopicAndUnauthenticatedSubscriptionAreDenied() {
    Authentication authentication = authentication(7L, "topic-user@example.com");

    assertThatThrownBy(
            () ->
                interceptor.preSend(subscribeMessage("/topic/private.7", authentication), channel))
        .isInstanceOf(AccessDeniedException.class)
        .hasMessageContaining("허용되지 않은");
    assertThatThrownBy(
            () -> interceptor.preSend(subscribeMessage("/topic/notify.7", null), channel))
        .isInstanceOf(AccessDeniedException.class)
        .hasMessageContaining("인증된 WebSocket");
  }

  private Message<?> connectMessage(String authorization) {
    StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
    if (authorization != null) {
      accessor.setNativeHeader("Authorization", authorization);
    }
    accessor.setLeaveMutable(true);
    return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
  }

  private Message<?> subscribeMessage(String destination, Authentication authentication) {
    StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
    accessor.setDestination(destination);
    accessor.setUser(authentication);
    accessor.setLeaveMutable(true);
    return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
  }

  private Authentication authentication(long memberId, String email) {
    PetjariUserPrincipal user = principal(memberId, email);
    return new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
  }

  private PetjariUserPrincipal principal(long memberId, String email) {
    return principal(memberId, email, "ACTIVE");
  }

  private PetjariUserPrincipal principal(long memberId, String email, String status) {
    User user = new User();
    user.setMemberId(memberId);
    user.setEmail(email);
    user.setName("웹소켓 회원");
    user.setPasswordHash("encoded-password");
    user.setRole("USER");
    user.setStatus(status);
    return new PetjariUserPrincipal(user);
  }
}
