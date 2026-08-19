package org.example.petjari.service;

import org.example.petjari.model.CategoryScores;
import org.example.petjari.model.FacilityCounts;
import org.example.petjari.model.PetFitWeights;
import org.example.petjari.model.PropertyForm;
import org.springframework.stereotype.Component;

/** 펫 적합도의 객관 점수와 사용자 가중 종합 점수를 계산하는 순수 로직. */
@Component
public class PetFitScoreCalculator {

  public static final double NEARBY_RADIUS_KM = 2.0;

  private static final int VETERINARY_FULL_COUNT = 3;
  private static final int WALKING_PARKS_FULL_COUNT = 2;
  private static final int DAILY_CONVENIENCE_FULL_COUNT = 5;
  private static final int PET_SERVICES_FULL_COUNT = 3;
  private static final int TRANSIT_FULL_COUNT = 2;

  /** 반려동물 정책·주거 안전 설비와 주변 생활 시설을 카테고리 점수로 변환한다. */
  public CategoryScores categoryScores(PropertyForm.PetPolicyInput policy, FacilityCounts counts) {
    PropertyForm.PetPolicyInput safePolicy = policy == null ? emptyPolicy() : policy;
    FacilityCounts safeCounts = counts == null ? new FacilityCounts(0, 0, 0, 0, 0) : counts;
    if (Boolean.FALSE.equals(safePolicy.petAllowed())) {
      return new CategoryScores(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
    }
    return new CategoryScores(
        accessScore(safePolicy),
        petMobilitySafetyScore(safePolicy),
        proximityScore(safeCounts.veterinary(), VETERINARY_FULL_COUNT),
        proximityScore(safeCounts.walkingParks(), WALKING_PARKS_FULL_COUNT),
        proximityScore(safeCounts.dailyConvenience(), DAILY_CONVENIENCE_FULL_COUNT),
        proximityScore(safeCounts.petServices(), PET_SERVICES_FULL_COUNT),
        proximityScore(safeCounts.transit(), TRANSIT_FULL_COUNT));
  }

  /** 정보가 없는 카테고리는 제외하고 남은 가중치를 재정규화한다. */
  public double weightedTotal(CategoryScores scores, PetFitWeights weights) {
    double sumScoreWeight = 0;
    double sumWeight = 0;
    double[][] pairs = {
      {valueOrUnavailable(scores.access()), weights.access()},
      {valueOrUnavailable(scores.petMobilitySafety()), weights.petMobilitySafety()},
      {valueOrUnavailable(scores.veterinary()), weights.veterinary()},
      {valueOrUnavailable(scores.walkingParks()), weights.walkingParks()},
      {valueOrUnavailable(scores.dailyConvenience()), weights.dailyConvenience()},
      {valueOrUnavailable(scores.petServices()), weights.petServices()},
      {valueOrUnavailable(scores.transit()), weights.transit()},
    };
    for (double[] pair : pairs) {
      if (pair[0] >= 0 && pair[1] > 0) {
        sumScoreWeight += pair[0] * pair[1];
        sumWeight += pair[1];
      }
    }
    return sumWeight <= 0 ? 0.0 : round2(sumScoreWeight / sumWeight);
  }

  public String grade(double total) {
    if (total >= 90) {
      return "A";
    }
    if (total >= 75) {
      return "B";
    }
    if (total >= 60) {
      return "C";
    }
    if (total >= 40) {
      return "D";
    }
    return "F";
  }

  private Double accessScore(PropertyForm.PetPolicyInput policy) {
    if (policy.hasElevator() == null) {
      return null;
    }
    return policy.hasElevator() ? 100.0 : 0.0;
  }

  private Double petMobilitySafetyScore(PropertyForm.PetPolicyInput policy) {
    double sum = 0;
    int signals = 0;
    Boolean[] safetySignals = {
      policy.petAllowed(),
      policy.hasSafetyGate(),
      policy.hasNonSlipFloor(),
      policy.hasBalconySafety(),
      policy.hasPetWashStation(),
      policy.hasSoundproofing()
    };
    for (Boolean signal : safetySignals) {
      if (signal != null) {
        sum += signal ? 100.0 : 0.0;
        signals++;
      }
    }
    return signals == 0 ? null : round2(sum / signals);
  }

  private Double proximityScore(int count, int fullCount) {
    if (count <= 0) {
      return 0.0;
    }
    return round2(Math.min(100.0, (double) count / fullCount * 100.0));
  }

  private static double valueOrUnavailable(Double value) {
    return value == null ? -1 : value;
  }

  private static double round2(double value) {
    return Math.round(value * 100.0) / 100.0;
  }

  private static PropertyForm.PetPolicyInput emptyPolicy() {
    return new PropertyForm.PetPolicyInput(
        null, null, null, null, null, null, null, null, null, null, null, null);
  }
}
