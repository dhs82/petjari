package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.example.petjari.model.CategoryScores;
import org.example.petjari.model.FacilityCounts;
import org.example.petjari.model.PetFitWeights;
import org.example.petjari.model.PropertyForm;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PetFitScoreCalculatorTest {

  private final PetFitScoreCalculator calculator = new PetFitScoreCalculator();

  @Test
  @DisplayName("엘리베이터와 반려동물 안전 설비를 독립 카테고리로 계산한다")
  void calculatesPolicyCategories() {
    CategoryScores scores =
        calculator.categoryScores(policy(true, true, true), new FacilityCounts(0, 0, 0, 0, 0));

    assertThat(scores.access()).isEqualTo(100.0);
    assertThat(scores.petMobilitySafety()).isEqualTo(100.0);
  }

  @Test
  @DisplayName("반려동물 불가 정책은 주변시설이 좋아도 모든 점수와 종합점수가 0이다")
  void disallowedPolicyHardGatesScore() {
    CategoryScores scores =
        calculator.categoryScores(policy(false, true, true), new FacilityCounts(9, 9, 9, 9, 9));

    assertThat(scores).isEqualTo(new CategoryScores(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0));
    assertThat(calculator.weightedTotal(scores, PetFitWeights.DEFAULT)).isZero();
    assertThat(calculator.grade(0)).isEqualTo("F");
  }

  @Test
  @DisplayName("정책 미확인은 정책 카테고리를 null로 표시하고 시설 점수는 사실대로 계산한다")
  void unknownPolicyKeepsUnavailableSignals() {
    CategoryScores scores =
        calculator.categoryScores(policy(null, null, null), new FacilityCounts(3, 2, 5, 3, 2));

    assertThat(scores.access()).isNull();
    assertThat(scores.petMobilitySafety()).isNull();
    assertThat(scores.veterinary()).isEqualTo(100.0);
    assertThat(scores.walkingParks()).isEqualTo(100.0);
    assertThat(scores.dailyConvenience()).isEqualTo(100.0);
    assertThat(scores.petServices()).isEqualTo(100.0);
    assertThat(scores.transit()).isEqualTo(100.0);
  }

  @Test
  @DisplayName("정보 없는 카테고리는 가중 평균에서 제외하고 재정규화한다")
  void weightedTotalExcludesNullCategories() {
    CategoryScores scores = new CategoryScores(100.0, null, 100.0, 0.0, null, null, null);
    PetFitWeights weights = new PetFitWeights(20, 25, 15, 10, 15, 15, 20);

    assertThat(calculator.weightedTotal(scores, weights)).isCloseTo(77.78, within(0.01));
  }

  @Test
  void gradeBoundaries() {
    assertThat(calculator.grade(90)).isEqualTo("A");
    assertThat(calculator.grade(75)).isEqualTo("B");
    assertThat(calculator.grade(60)).isEqualTo("C");
    assertThat(calculator.grade(40)).isEqualTo("D");
    assertThat(calculator.grade(39.99)).isEqualTo("F");
  }

  private PropertyForm.PetPolicyInput policy(Boolean petAllowed, Boolean elevator, Boolean safe) {
    return new PropertyForm.PetPolicyInput(
        petAllowed,
        Boolean.TRUE.equals(petAllowed) ? List.of("DOG", "CAT") : List.of(),
        Boolean.TRUE.equals(petAllowed) ? "ANY" : null,
        Boolean.TRUE.equals(petAllowed) ? 2 : 0,
        0L,
        elevator,
        safe,
        safe,
        safe,
        safe,
        safe,
        null);
  }
}
