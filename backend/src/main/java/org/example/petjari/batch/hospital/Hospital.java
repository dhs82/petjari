package org.example.petjari.batch.hospital;

import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * hospitals 한 행에 대응하는 정규화 도메인 아이템(Silver/Gold).
 *
 * <p>{@link RawHospital}을 {@link HospitalNormalizeProcessor}가 변환해 만든다. 좌표는 도메인
 * 표준(latitude/longitude)으로 통일한다 (HIRA 원본은 XPos=경도, YPos=위도).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Hospital {

  private String ykiho;
  private String name;
  private String classCode;
  private String className;
  private Long regionId;
  private String address;
  private String postNo;
  private String phone;
  private String homepageUrl;
  private LocalDate establishedOn;
  private Integer doctorTotalCount;
  private BigDecimal latitude;
  private BigDecimal longitude;
}
