package org.example.petjari.batch.facility;

import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.stereotype.Component;

/**
 * 장애인편의시설 검증 + 정규화 Processor — {@link RawDisabledFacility} → {@link DisabledFacility}.
 *
 * <p>자연키(wfcltId)가 없으면 제외(null). 좌표가 한국 영역(위도 33~39, 경도 124~132)을 벗어나면 좌표만 비운다. {@code
 * salStaDivCd=Y}이면 영업중으로 매핑한다.
 */
@Component
public class DisabledFacilityProcessor
    implements ItemProcessor<RawDisabledFacility, DisabledFacility> {

  private static final Logger log = LoggerFactory.getLogger(DisabledFacilityProcessor.class);

  private static final BigDecimal LAT_MIN = new BigDecimal("33");
  private static final BigDecimal LAT_MAX = new BigDecimal("39");
  private static final BigDecimal LNG_MIN = new BigDecimal("124");
  private static final BigDecimal LNG_MAX = new BigDecimal("132");

  @Override
  public DisabledFacility process(RawDisabledFacility raw) {
    if (raw.getWfcltId() == null || raw.getWfcltId().isBlank()) {
      log.warn("Skip disabled facility without wfcltId: faclNm={}", raw.getFaclNm());
      return null;
    }
    BigDecimal lat = inRange(raw.getFaclLat(), LAT_MIN, LAT_MAX) ? raw.getFaclLat() : null;
    BigDecimal lng = inRange(raw.getFaclLng(), LNG_MIN, LNG_MAX) ? raw.getFaclLng() : null;
    if (lat == null || lng == null) {
      lat = null;
      lng = null;
    }
    String name =
        (raw.getFaclNm() == null || raw.getFaclNm().isBlank()) ? "(이름미상)" : raw.getFaclNm();
    return DisabledFacility.builder()
        .wfcltId(raw.getWfcltId())
        .name(name)
        .facilityType(raw.getFaclTyCd())
        .address(raw.getLcMnad())
        .operating(!"N".equalsIgnoreCase(raw.getSalStaDivCd()))
        .latitude(lat)
        .longitude(lng)
        .build();
  }

  private boolean inRange(BigDecimal value, BigDecimal min, BigDecimal max) {
    return value != null && value.compareTo(min) >= 0 && value.compareTo(max) <= 0;
  }
}
