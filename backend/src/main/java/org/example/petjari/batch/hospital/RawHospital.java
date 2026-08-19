package org.example.petjari.batch.hospital;

import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * raw_hospitals 한 행에 대응하는 배치 아이템(Bronze).
 *
 * <p>FETCH 스텝: API 응답 1건 → 이 객체 → raw_hospitals UPSERT. NORMALIZE 스텝: raw_hospitals SELECT → 이 객체 →
 * {@link Hospital}로 정제. {@code rawPayload}는 API 응답 row를 직렬화한 JSON 문자열을 그대로 보관한다.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RawHospital {

  private Long id;
  private String ykiho;
  private String rawPayload;
  private String requestParams;

  // 발췌 컬럼 (검색·매핑용)
  private String yadmNm;
  private String clCd;
  private String clCdNm;
  private String sidoCd;
  private String sggCd;
  private String emdongNm;
  private String postNo;
  private String addr;
  private String telno;
  private String hospUrl;
  private String estbDd;
  private Integer drTotCnt;
  private BigDecimal xPos;
  private BigDecimal yPos;
}
