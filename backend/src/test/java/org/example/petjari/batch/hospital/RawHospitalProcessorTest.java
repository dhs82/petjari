package org.example.petjari.batch.hospital;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RawHospitalProcessorTest {

  private final RawHospitalProcessor processor = new RawHospitalProcessor();

  @Test
  @DisplayName("자연키(ykiho)와 좌표가 정상이면 그대로 통과한다")
  void passesValidItem() {
    RawHospital item =
        RawHospital.builder()
            .ykiho("Y-001")
            .yadmNm("한빛병원")
            .rawPayload("{}")
            .xPos(new BigDecimal("127.0276"))
            .yPos(new BigDecimal("37.4979"))
            .build();

    RawHospital result = processor.process(item);

    assertThat(result).isNotNull();
    assertThat(result.getXPos()).isEqualByComparingTo("127.0276");
    assertThat(result.getYPos()).isEqualByComparingTo("37.4979");
  }

  @Test
  @DisplayName("ykiho가 비어 있으면 적재 대상에서 제외(null)한다")
  void filtersItemWithoutYkiho() {
    RawHospital item = RawHospital.builder().ykiho("  ").yadmNm("이름만 있음").rawPayload("{}").build();

    assertThat(processor.process(item)).isNull();
  }

  @Test
  @DisplayName("좌표가 한국 영역을 벗어나면 좌표만 비우고 행은 보존한다")
  void clearsOutOfRangeCoordinates() {
    RawHospital item =
        RawHospital.builder()
            .ykiho("Y-002")
            .yadmNm("해외병원")
            .rawPayload("{}")
            .xPos(new BigDecimal("0.0"))
            .yPos(new BigDecimal("0.0"))
            .build();

    RawHospital result = processor.process(item);

    assertThat(result).isNotNull();
    assertThat(result.getXPos()).isNull();
    assertThat(result.getYPos()).isNull();
  }
}
