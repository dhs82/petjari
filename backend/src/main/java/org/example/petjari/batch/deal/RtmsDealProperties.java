package org.example.petjari.batch.deal;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 국토부 실거래가(RTMS) 호출 설정. {@code petjari.external.rtms-deal.*} 바인딩.
 *
 * <p>{@code types}는 dealType(APT_TRADE/APT_RENT/RH_TRADE/RH_RENT)별 엔드포인트 맵. ⚠ data.go.kr WAF가
 * 비-브라우저 User-Agent를 400 Request Blocked로 막으므로 {@code userAgent}를 반드시 보낸다.
 */
@ConfigurationProperties(prefix = "petjari.external.rtms-deal")
public record RtmsDealProperties(
    String serviceKey,
    String userAgent,
    int connectTimeoutMs,
    int readTimeoutMs,
    Map<String, Endpoint> types) {

  /** dealType별 엔드포인트. */
  public record Endpoint(String baseUrl, String operation) {}

  public Endpoint endpoint(String dealType) {
    return types == null ? null : types.get(dealType);
  }
}
