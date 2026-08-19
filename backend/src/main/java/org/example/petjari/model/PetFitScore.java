package org.example.petjari.model;

import java.util.List;

/**
 * 매물 펫 적합도 점수 응답. {@code total}은 사용자 가중치를 적용한 개인화 점수이며, {@code categories}는 카테고리별 객관 점수(0~100)와 적용
 * 가중치를 담는다. 점수가 아직 산정되지 않았으면 {@code calculated == false}.
 */
public record PetFitScore(
    long propertyId,
    boolean calculated,
    Double total,
    String grade,
    String policyCompatibility,
    PetFitWeights weights,
    List<Category> categories,
    String calculatedAt) {

  /**
   * 카테고리별 점수 한 줄.
   *
   * @param available 객관 점수가 존재하는지(false면 정보 없음 → 가중 평균에서 제외)
   */
  public record Category(String key, String label, Double score, int weight, boolean available) {}

  /** 점수 미산정 상태 응답. */
  public static PetFitScore notCalculated(long propertyId, PetFitWeights weights) {
    return new PetFitScore(propertyId, false, null, null, "UNKNOWN", weights, List.of(), null);
  }
}
