package org.example.petjari.ingest;

import java.math.BigDecimal;

/**
 * 통합 {@code facilities} 테이블에 적재할 한 행. 파일 로더(학교·상가·약국·공원 등)가 공통으로 사용한다.
 *
 * @param facilityType 펫 점수 정본은 VETERINARY | WALKING_PARK | PET_SERVICE | CONVENIENCE | SUBWAY.
 *     HOSPITAL | SCHOOL | DISABLED_FACILITY 등은 일반 지역정보로만 보존한다.
 * @param externalId 원천 자연키(멱등 upsert 키)
 * @param attributesJson 타입별 부가정보 JSON ({@link
 *     org.example.petjari.batch.support.FacilityAttributes})
 */
public record FacilityRow(
    String facilityType,
    String externalId,
    String name,
    String address,
    BigDecimal latitude,
    BigDecimal longitude,
    String attributesJson,
    String source) {}
