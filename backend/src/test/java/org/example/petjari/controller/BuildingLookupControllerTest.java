package org.example.petjari.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import org.example.petjari.batch.building.BuildingInfo;
import org.example.petjari.batch.building.BuildingRegisterApiClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 건축물대장 자동조회 응답 매핑·폴백 동작 단위 검증(외부 API는 모킹). */
class BuildingLookupControllerTest {

  private final BuildingRegisterApiClient apiClient = mock(BuildingRegisterApiClient.class);
  private final BuildingLookupController controller = new BuildingLookupController(apiClient);

  private static BuildingInfo building(Integer elevatorCount, String name) {
    return new BuildingInfo(
        "PK-1",
        "11110",
        "10100",
        "0001",
        "0002",
        "지번주소",
        "도로명주소",
        name,
        "공동주택",
        new BigDecimal("1000.0"),
        15,
        2,
        elevatorCount,
        "20200101");
  }

  @Test
  @DisplayName("승강기 있는 건물 → found=true, hasElevator=true, 승강기수·건물명 매핑")
  void mapsBuildingWithElevator() {
    when(apiClient.fetchBuilding(any(), any(), any(), any(), any()))
        .thenReturn(Optional.of(building(3, "해솔빌라")));

    Map<String, Object> result = controller.resolve("1111010100", "1", "2", "0");

    assertThat(result.get("found")).isEqualTo(true);
    assertThat(result.get("hasElevator")).isEqualTo(true);
    assertThat(result.get("elevatorCount")).isEqualTo(3);
    assertThat(result.get("buildingName")).isEqualTo("해솔빌라");
    assertThat(result.get("buildingPk")).isEqualTo("PK-1");
  }

  @Test
  @DisplayName("승강기 0대 → hasElevator=false")
  void mapsBuildingWithoutElevator() {
    when(apiClient.fetchBuilding(any(), any(), any(), any(), any()))
        .thenReturn(Optional.of(building(0, "빌라")));

    Map<String, Object> result = controller.resolve("1111010100", "12", "0", "0");

    assertThat(result.get("found")).isEqualTo(true);
    assertThat(result.get("hasElevator")).isEqualTo(false);
  }

  @Test
  @DisplayName("해당 필지 없음 → found=false")
  void notFoundWhenEmpty() {
    when(apiClient.fetchBuilding(any(), any(), any(), any(), any())).thenReturn(Optional.empty());

    assertThat(controller.resolve("1111010100", "1", "0", "0").get("found")).isEqualTo(false);
  }

  @Test
  @DisplayName("외부 API 오류(키 미설정 등) → found=false로 폴백(예외 전파 안 함)")
  void failSoftOnException() {
    when(apiClient.fetchBuilding(any(), any(), any(), any(), any()))
        .thenThrow(new IllegalStateException("no service key"));

    assertThat(controller.resolve("1111010100", "1", "0", "0").get("found")).isEqualTo(false);
  }

  @Test
  @DisplayName("법정동코드/번지 부족 → 조회 시도 없이 found=false")
  void notFoundWhenAddressInsufficient() {
    assertThat(controller.resolve("111", "1", "0", "0").get("found")).isEqualTo(false);
    assertThat(controller.resolve("1111010100", "", "0", "0").get("found")).isEqualTo(false);
  }
}
