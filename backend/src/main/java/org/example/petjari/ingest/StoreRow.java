package org.example.petjari.ingest;

import java.math.BigDecimal;

/**
 * 상가업소 원천 한 행 → {@code commercial_stores} 테이블. 전 업종 원본이므로 펫서비스로 일괄 간주하지 않는다.
 *
 * @param storeNo 상가업소번호(자연키, 멱등 upsert 키)
 */
public record StoreRow(
    String storeNo,
    String name,
    String branch,
    String catLarge,
    String catMid,
    String catSmall,
    String sidoName,
    String sigunguCode,
    String sigunguName,
    String adminDongCode,
    String adminDongName,
    String jibunAddress,
    String roadAddress,
    BigDecimal latitude,
    BigDecimal longitude) {}
