package org.example.petjari.batch.facility;

import java.math.BigDecimal;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

/** getDisConvFaclList 응답 1건(servList)의 원시 발췌. Reader가 emit, Processor가 도메인으로 매핑한다. */
@Getter
@Setter
@Builder
public class RawDisabledFacility {

  private String wfcltId; // 복지로 시설 ID (자연키)
  private String faclNm; // 시설명
  private String faclTyCd; // 시설유형(텍스트)
  private String lcMnad; // 시설 기본주소
  private String salStaDivCd; // Y:영업 N:폐업
  private BigDecimal faclLat; // 위도
  private BigDecimal faclLng; // 경도
}
