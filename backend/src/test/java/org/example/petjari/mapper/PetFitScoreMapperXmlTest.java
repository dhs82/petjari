package org.example.petjari.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class PetFitScoreMapperXmlTest {

  @Test
  void nearbyCountUsesBoundingPrefilterAndExactSphericalRadius() throws IOException {
    String xml;
    try (var input =
        getClass().getClassLoader().getResourceAsStream("mapper/PetFitScoreMapper.xml")) {
      assertThat(input).isNotNull();
      xml = new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }

    assertThat(xml)
        .contains("latitude BETWEEN #{minLat} AND #{maxLat}")
        .contains("longitude BETWEEN #{minLng} AND #{maxLng}")
        .contains("ST_Distance_Sphere")
        .contains("POINT(longitude, latitude)")
        .contains("POINT(#{lng}, #{lat})")
        .contains("#{radiusMeters}");
  }
}
