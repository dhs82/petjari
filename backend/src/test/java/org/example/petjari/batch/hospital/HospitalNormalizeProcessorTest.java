package org.example.petjari.batch.hospital;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class HospitalNormalizeProcessorTest {

  private final HospitalNormalizeProcessor processor = new HospitalNormalizeProcessor();

  @Test
  @DisplayName("raw를 도메인으로 매핑하고 좌표를 표준(위도/경도)으로 통일한다")
  void mapsRawToDomain() {
    RawHospital raw =
        RawHospital.builder()
            .ykiho("Y-001")
            .yadmNm("한빛병원")
            .clCd("01")
            .clCdNm("종합병원")
            .addr("서울시 강남구")
            .telno("02-000-0000")
            .estbDd("20100101")
            .drTotCnt(12)
            .xPos(new BigDecimal("127.0276")) // 경도
            .yPos(new BigDecimal("37.4979")) // 위도
            .build();

    Hospital hospital = processor.process(raw);

    assertThat(hospital.getYkiho()).isEqualTo("Y-001");
    assertThat(hospital.getName()).isEqualTo("한빛병원");
    assertThat(hospital.getClassName()).isEqualTo("종합병원");
    assertThat(hospital.getLongitude()).isEqualByComparingTo("127.0276");
    assertThat(hospital.getLatitude()).isEqualByComparingTo("37.4979");
    assertThat(hospital.getEstablishedOn()).isEqualTo(LocalDate.of(2010, 1, 1));
    assertThat(hospital.getDoctorTotalCount()).isEqualTo(12);
    assertThat(hospital.getRegionId()).isNull();
  }

  @Test
  @DisplayName("병원명이 없으면 NOT NULL 보장을 위해 자리표시자를 채운다")
  void fillsPlaceholderWhenNameMissing() {
    RawHospital raw = RawHospital.builder().ykiho("Y-002").yadmNm(null).build();

    Hospital hospital = processor.process(raw);

    assertThat(hospital.getName()).isEqualTo("(이름미상)");
  }

  @Test
  @DisplayName("개설일자가 형식에 맞지 않으면 null로 둔다")
  void leavesDateNullWhenInvalid() {
    RawHospital raw = RawHospital.builder().ykiho("Y-003").yadmNm("병원").estbDd("9999").build();

    Hospital hospital = processor.process(raw);

    assertThat(hospital.getEstablishedOn()).isNull();
  }
}
