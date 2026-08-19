package org.example.petjari.model;

/**
 * 펫 적합도 맞춤 검색 결과 한 건 — 매물 요약 + 카테고리별 객관 점수. 개인화 종합점수는 프론트가 사용자 가중치로 계산하므로 여기엔 담지 않는다.
 *
 * @param scored 점수가 산정된 매물인지(미산정이면 categories의 모든 값 null)
 */
public record ScoredProperty(
    long id,
    String source,
    String title,
    String address,
    String tradeType,
    String propertyType,
    Long depositAmount,
    Long monthlyRent,
    Long saleAmount,
    Double latitude,
    Double longitude,
    boolean scored,
    String policyCompatibility,
    CategoryScores categories,
    String calculatedAt) {

  /** 결과 출처. PROPERTY=중개사 매물, DEAL=공공 실거래가. */
  public static final String SOURCE_PROPERTY = "PROPERTY";

  public static final String SOURCE_DEAL = "DEAL";
}
