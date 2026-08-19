package org.example.petjari.batch.building;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 국토부 건축HUB 건축물대장 표제부(getBrTitleInfo) 호출 설정. {@code petjari.external.building-register.*} 바인딩.
 *
 * <p>{@code serviceKey}는 디코딩 키를 환경변수로 주입한다(1회 인코딩). 응답은 JSON({@code _type=json}).
 */
@ConfigurationProperties(prefix = "petjari.external.building-register")
public record BuildingRegisterProperties(
    String baseUrl, String operation, String serviceKey, int connectTimeoutMs, int readTimeoutMs) {}
