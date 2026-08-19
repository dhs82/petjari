package org.example.petjari.batch.facility;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 한국사회보장정보원 장애인편의시설(getDisConvFaclList) 호출 설정. {@code petjari.external.disabled-facility.*} 바인딩.
 *
 * <p>{@code serviceKey}는 디코딩 키를 환경변수로 주입한다(HTTP 클라이언트가 쿼리 파라미터를 1회 인코딩). 응답은 XML.
 */
@ConfigurationProperties(prefix = "petjari.external.disabled-facility")
public record DisabledFacilityProperties(
    String baseUrl,
    String operation,
    String serviceKey,
    int defaultNumOfRows,
    int defaultMaxPages,
    int connectTimeoutMs,
    int readTimeoutMs) {}
