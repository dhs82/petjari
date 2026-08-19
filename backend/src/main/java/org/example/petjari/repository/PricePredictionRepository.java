package org.example.petjari.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.example.petjari.mapper.PricePredictionMapper;
import org.springframework.stereotype.Repository;

/**
 * 가격 예측용 실거래가 comparable 조회. 동일 시군구·거래유형·유사 전용면적·최근 거래를 모아 단가(원/㎡) 통계를 내는 데 쓴다(현업 비교사례 방식). 금액 단위는
 * transaction_deals 그대로 원.
 */
@Repository
public class PricePredictionRepository {

  /** 전월세 구분 모드. */
  public enum RentMode {
    NONE,
    JEONSE,
    WOLSE
  }

  private final PricePredictionMapper pricePredictionMapper;

  public PricePredictionRepository(PricePredictionMapper pricePredictionMapper) {
    this.pricePredictionMapper = pricePredictionMapper;
  }

  /** 비교사례 거래 목록(최근순). */
  public List<Map<String, Object>> comparables(
      String dbType,
      String sigunguCd,
      String umdName,
      double minArea,
      double maxArea,
      RentMode rentMode,
      LocalDate since,
      int limit) {
    return pricePredictionMapper.comparables(
        dbType,
        sigunguCd,
        normalizeUmdName(umdName),
        minArea,
        maxArea,
        rentMode.name(),
        since,
        Math.max(1, Math.min(limit, 300)));
  }

  /** 월별 평균 단가(원/㎡) 추이. */
  public List<Map<String, Object>> monthlyPricePerM2(
      String dbType,
      String sigunguCd,
      String umdName,
      double minArea,
      double maxArea,
      RentMode rentMode,
      LocalDate since) {
    return pricePredictionMapper.monthlyPricePerM2(
        dbType, sigunguCd, normalizeUmdName(umdName), minArea, maxArea, rentMode.name(), since);
  }

  private String normalizeUmdName(String umdName) {
    return umdName == null || umdName.isBlank() ? null : umdName.trim();
  }
}
