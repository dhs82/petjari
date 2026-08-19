package org.example.petjari.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.example.petjari.model.CategoryScores;
import org.example.petjari.model.PetFitScore;
import org.example.petjari.model.PetFitWeights;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.repository.PetFitScoreRepository;
import org.example.petjari.repository.PetFitScoreRepository.StoredScore;
import org.junit.jupiter.api.Test;

class PetFitScoreServiceTest {

  @Test
  void explicitlyDisallowedPolicyHardGatesEvenAStaleHighStoredScore() {
    PetFitScoreRepository repository = mock(PetFitScoreRepository.class);
    when(repository.findPetPolicy(7L))
        .thenReturn(
            new PropertyForm.PetPolicyInput(
                false, List.of(), null, 0, 0L, true, true, true, true, true, true, "입주 불가"));
    when(repository.findScores(7L))
        .thenReturn(
            Optional.of(
                new StoredScore(
                    new CategoryScores(100.0, 100.0, 100.0, 100.0, 100.0, 100.0, 100.0),
                    "2026-08-19T10:00:00")));
    PetFitScoreService service = new PetFitScoreService(repository, new PetFitScoreCalculator());

    PetFitScore score = service.getScore(7L, PetFitWeights.DEFAULT);

    assertThat(score.total()).isZero();
    assertThat(score.grade()).isEqualTo("F");
    assertThat(score.policyCompatibility()).isEqualTo("INCOMPATIBLE");
    assertThat(score.categories()).allMatch(category -> category.score() == 0.0);
  }
}
