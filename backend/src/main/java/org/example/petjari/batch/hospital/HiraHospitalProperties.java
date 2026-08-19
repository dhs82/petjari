package org.example.petjari.batch.hospital;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 건강보험심사평가원 병원정보서비스 호출 설정. {@code petjari.external.hira-hospital.*} 바인딩.
 *
 * <p>{@code serviceKey}는 <b>디코딩 키</b>를 환경변수로 주입한다(HTTP 클라이언트가 쿼리 파라미터를 자동 인코딩). 실제 키 값은 코드/yml에 두지
 * 않는다.
 */
@ConfigurationProperties(prefix = "petjari.external.hira-hospital")
public record HiraHospitalProperties(
    String baseUrl,
    String operation,
    String serviceKey,
    int defaultNumOfRows,
    int defaultMaxPages,
    int connectTimeoutMs,
    int readTimeoutMs) {}
