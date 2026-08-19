package org.example.petjari.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class PetNeighborhoodAnalysisMapperXmlTest {

  @Test
  void queriesOnlyCanonicalPetLifeFacilityTypes() throws Exception {
    String xml =
        Files.readString(Path.of("src/main/resources/mapper/PetNeighborhoodAnalysisMapper.xml"));
    assertThat(xml)
        .contains("VETERINARY", "WALKING_PARK", "PET_SERVICE", "CONVENIENCE", "SUBWAY")
        .doesNotContain("DISABLED_FACILITY");
  }

  @Test
  void derivesDailyConvenienceOnlyFromExplicitRetailCategories() throws Exception {
    String xml = Files.readString(Path.of("src/main/resources/mapper/StoreUpsertMapper.xml"));

    assertThat(xml)
        .contains("소매", "종합소매점", "편의점", "슈퍼마켓")
        .doesNotContain("\uFFFD", "\u0080", "PET_SERVICE");
  }
}
