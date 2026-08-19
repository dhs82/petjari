package org.example.petjari.batch.hospital;

import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.stereotype.Component;

/**
 * FETCH 스텝 검증 Processor.
 *
 * <p>자연키({@code ykiho})가 없는 행은 적재 대상에서 제외(null 반환)한다. 좌표가 한국 영역(위도 33~39, 경도 124~132)을 벗어나면 잘못된 값으로
 * 보고 좌표만 비운다(행은 보존). raw는 원본 보존이 원칙이므로 그 외 값은 가공하지 않는다.
 */
@Component
public class RawHospitalProcessor implements ItemProcessor<RawHospital, RawHospital> {

  private static final Logger log = LoggerFactory.getLogger(RawHospitalProcessor.class);

  private static final BigDecimal LAT_MIN = new BigDecimal("33");
  private static final BigDecimal LAT_MAX = new BigDecimal("39");
  private static final BigDecimal LNG_MIN = new BigDecimal("124");
  private static final BigDecimal LNG_MAX = new BigDecimal("132");

  @Override
  public RawHospital process(RawHospital item) {
    if (item.getYkiho() == null || item.getYkiho().isBlank()) {
      log.warn("Skip hospital without ykiho: yadmNm={}", item.getYadmNm());
      return null;
    }
    if (!inRange(item.getYPos(), LAT_MIN, LAT_MAX) || !inRange(item.getXPos(), LNG_MIN, LNG_MAX)) {
      item.setXPos(null);
      item.setYPos(null);
    }
    return item;
  }

  private boolean inRange(BigDecimal value, BigDecimal min, BigDecimal max) {
    return value != null && value.compareTo(min) >= 0 && value.compareTo(max) <= 0;
  }
}
