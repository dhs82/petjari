package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;
import org.example.petjari.model.NearbyFacilityChat;
import org.example.petjari.repository.PetNeighborhoodAnalysisRepository;
import org.example.petjari.repository.PetNeighborhoodAnalysisRepository.DistrictMetrics;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PetNeighborhoodAnalysisServiceTest {

  @Mock private PetNeighborhoodAnalysisRepository repository;

  @Test
  void ranksDistrictsUsingDedicatedPetAmenities() {
    when(repository.findDistrictMetrics("서울특별시", "마포구"))
        .thenReturn(
            List.of(
                new DistrictMetrics("합정동", 2, 1, 3, 5, 2),
                new DistrictMetrics("망원동", 0, 1, 0, 2, 1)));
    PetNeighborhoodAnalysisService service = new PetNeighborhoodAnalysisService(repository);

    NearbyFacilityChat.PetNeighborhoodAnalysis analysis =
        service
            .analyze(
                new NearbyFacilityChat.Request("강아지와 살기 좋은 곳", List.of(), "서울특별시", "마포구", "DOG"))
            .orElseThrow();

    assertThat(analysis.petType()).isEqualTo("DOG");
    assertThat(analysis.districts()).extracting("dongName").containsExactly("합정동", "망원동");
    assertThat(analysis.districts().getFirst().petLifeScore())
        .isGreaterThan(analysis.districts().getLast().petLifeScore());
  }

  @Test
  void requiresExplicitRegionForGroundedAnalysis() {
    PetNeighborhoodAnalysisService service = new PetNeighborhoodAnalysisService(repository);
    assertThat(service.analyze(new NearbyFacilityChat.Request("추천해줘", List.of()))).isEmpty();
  }
}
