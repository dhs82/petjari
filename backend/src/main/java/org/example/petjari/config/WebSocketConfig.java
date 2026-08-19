package org.example.petjari.config;

import java.util.Arrays;
import org.example.petjari.security.WebSocketAuthorizationInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * 채팅 실시간 푸시용 STOMP/WebSocket. 핸드셰이크 엔드포인트는 {@code /ws}(컨텍스트 포함 {@code /petjari/ws}), SockJS 폴백 지원.
 *
 * <p>메시지 전송·이력은 REST(인증·검증)로 처리하고, 저장 후 서버가 {@code /topic/chat.{roomId}}로 broadcast한다. 클라이언트는 해당
 * 토픽을 구독해 즉시 수신한다.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

  private final WebSocketAuthorizationInterceptor authorizationInterceptor;
  private final String[] allowedOriginPatterns;

  public WebSocketConfig(
      WebSocketAuthorizationInterceptor authorizationInterceptor,
      @Value("${petjari.web.cors.allowed-origins:http://localhost:5173}") String allowedOrigins) {
    this.authorizationInterceptor = authorizationInterceptor;
    this.allowedOriginPatterns =
        Arrays.stream(allowedOrigins.split(","))
            .map(String::trim)
            .filter(StringUtils::hasText)
            .toArray(String[]::new);
  }

  @Override
  public void configureMessageBroker(MessageBrokerRegistry registry) {
    registry.enableSimpleBroker("/topic");
    registry.setApplicationDestinationPrefixes("/app");
  }

  @Override
  public void configureClientInboundChannel(ChannelRegistration registration) {
    registration.interceptors(authorizationInterceptor);
  }

  @Override
  public void registerStompEndpoints(StompEndpointRegistry registry) {
    // 네이티브 WebSocket(프론트 기본). 컨텍스트 포함 경로는 /petjari/ws.
    registry.addEndpoint("/ws").setAllowedOriginPatterns(allowedOriginPatterns);
    // SockJS 폴백(구형 브라우저/프록시).
    registry.addEndpoint("/ws-sockjs").setAllowedOriginPatterns(allowedOriginPatterns).withSockJS();
  }
}
