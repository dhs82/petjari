package org.example.petjari.batch.hospital;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.stereotype.Component;

/**
 * NORMALIZE 스텝 Processor — {@link RawHospital} → {@link Hospital} 정제 매핑.
 *
 * <p>좌표를 도메인 표준으로 통일하고(HIRA XPos=경도→longitude, YPos=위도→latitude), 개설일자(YYYYMMDD 문자열)를 {@link
 * LocalDate}로 변환한다.
 *
 * <p>region_id 매핑은 보류한다: HIRA 시도/시군구 코드는 행정표준코드와 체계가 달라 별도 매핑 테이블이 필요하다(후속 작업). 지금은 null로 둔다.
 */
@Component
public class HospitalNormalizeProcessor implements ItemProcessor<RawHospital, Hospital> {

  private static final Logger log = LoggerFactory.getLogger(HospitalNormalizeProcessor.class);
  private static final DateTimeFormatter YYYYMMDD = DateTimeFormatter.ofPattern("yyyyMMdd");

  @Override
  public Hospital process(RawHospital raw) {
    String name = (raw.getYadmNm() == null || raw.getYadmNm().isBlank()) ? null : raw.getYadmNm();
    if (name == null) {
      log.warn("Hospital name missing, using placeholder: ykiho={}", raw.getYkiho());
      name = "(이름미상)";
    }
    return Hospital.builder()
        .ykiho(raw.getYkiho())
        .name(name)
        .classCode(raw.getClCd())
        .className(raw.getClCdNm())
        .regionId(null)
        .address(raw.getAddr())
        .postNo(raw.getPostNo())
        .phone(raw.getTelno())
        .homepageUrl(raw.getHospUrl())
        .establishedOn(parseDate(raw.getEstbDd()))
        .doctorTotalCount(raw.getDrTotCnt())
        .latitude(raw.getYPos())
        .longitude(raw.getXPos())
        .build();
  }

  private LocalDate parseDate(String yyyymmdd) {
    if (yyyymmdd == null || yyyymmdd.length() != 8) {
      return null;
    }
    try {
      return LocalDate.parse(yyyymmdd, YYYYMMDD);
    } catch (Exception e) {
      return null;
    }
  }
}
