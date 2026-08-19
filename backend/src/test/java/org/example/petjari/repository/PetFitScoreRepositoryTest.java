package org.example.petjari.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.example.petjari.mapper.PetFitScoreMapper;
import org.example.petjari.model.ScoredProperty;
import org.junit.jupiter.api.Test;

class PetFitScoreRepositoryTest {

  @Test
  void unknownElevatorPolicyRemainsNullableWithoutUnboxingFailure() {
    PetFitScoreMapper mapper = mock(PetFitScoreMapper.class);
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("pet_allowed", null);
    row.put("official_elevator_count", null);
    row.put("has_elevator", null);
    when(mapper.findPetPolicy(5L)).thenReturn(List.of(row));

    assertThat(new PetFitScoreRepository(mapper).findPetPolicy(5L).hasElevator()).isNull();
  }

  @Test
  void petFitSearchHardGatesStalePositiveCategoriesForDisallowedPolicy() {
    PetFitScoreMapper mapper = mock(PetFitScoreMapper.class);
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", 77L);
    row.put("title", "반려동물 입주 불가 매물");
    row.put("address", "서울특별시 종로구");
    row.put("trade_type", "JEONSE");
    row.put("property_type", "VILLA");
    row.put("latitude", 37.58);
    row.put("longitude", 126.97);
    row.put("pet_allowed", false);
    row.put("access_score", 100.0);
    row.put("pet_mobility_safety_score", 100.0);
    row.put("veterinary_score", 100.0);
    row.put("walking_parks_score", 100.0);
    row.put("daily_convenience_score", 100.0);
    row.put("pet_services_score", 100.0);
    row.put("transit_score", 100.0);
    row.put("calculated_at", LocalDateTime.of(2026, 8, 19, 10, 0));
    when(mapper.findScoredProperties(any(), any(), any(), anyInt())).thenReturn(List.of(row));

    ScoredProperty result =
        new PetFitScoreRepository(mapper).findScoredProperties(null, null, null, 10).get(0);

    assertThat(result.scored()).isTrue();
    assertThat(result.policyCompatibility()).isEqualTo("INCOMPATIBLE");
    assertThat(result.categories().access()).isZero();
    assertThat(result.categories().petMobilitySafety()).isZero();
    assertThat(result.categories().veterinary()).isZero();
    assertThat(result.categories().walkingParks()).isZero();
    assertThat(result.categories().dailyConvenience()).isZero();
    assertThat(result.categories().petServices()).isZero();
    assertThat(result.categories().transit()).isZero();
  }
}
