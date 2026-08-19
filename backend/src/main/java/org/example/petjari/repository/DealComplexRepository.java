package org.example.petjari.repository;

import java.util.List;
import java.util.Map;
import org.example.petjari.mapper.DealComplexMapper;
import org.springframework.stereotype.Repository;

/**
 * 실거래가 단지 단위 조회. transaction_deals(거래 1건=1행)를 단지(단지명+법정동+시군구)로 묶어 디자인의 "실거래가" 모드(단지 카드 + 상세 거래내역 +
 * 시세 추이)를 지원한다. 프론트 dealType 코드(apt-deal 등)를 DB enum(APT_TRADE 등)으로 매핑한다.
 */
@Repository
public class DealComplexRepository {

  private static final Map<String, String> DEAL_TYPE_MAP =
      Map.of(
          "apt-deal", "APT_TRADE",
          "apt-rent", "APT_RENT",
          "multi-deal", "RH_TRADE",
          "multi-rent", "RH_RENT");

  private final DealComplexMapper dealComplexMapper;

  public DealComplexRepository(DealComplexMapper dealComplexMapper) {
    this.dealComplexMapper = dealComplexMapper;
  }

  private String toDbType(String dealType) {
    return DEAL_TYPE_MAP.getOrDefault(dealType, "APT_TRADE");
  }

  /** 단지 목록(집계): 시군구(앞 5자리) 또는 법정동으로 필터. 거래 많은 순. */
  public List<Map<String, Object>> listComplexes(
      String dealType, String gugunCode, String dongName, int limit) {
    String normalizedGugunCode = null;
    if (gugunCode != null && !gugunCode.isBlank()) {
      normalizedGugunCode = gugunCode.substring(0, Math.min(5, gugunCode.length()));
    }
    String normalizedDongName = null;
    if (dongName != null && !dongName.isBlank()) {
      normalizedDongName = dongName.trim();
    }

    return dealComplexMapper.listComplexes(
        toDbType(dealType),
        normalizedGugunCode,
        normalizedDongName,
        Math.max(1, Math.min(limit, 500)));
  }

  /** 단지의 거래 내역(최근순). */
  public List<Map<String, Object>> complexDeals(
      String dealType, String aptName, String umdName, String sigunguCd) {
    return dealComplexMapper.complexDeals(toDbType(dealType), aptName, umdName, sigunguCd);
  }

  /** 단지의 월별 평균가 추이(시세 추이 차트용). */
  public List<Map<String, Object>> monthlyTrend(
      String dealType, String aptName, String umdName, String sigunguCd) {
    return dealComplexMapper.monthlyTrend(toDbType(dealType), aptName, umdName, sigunguCd);
  }
}
