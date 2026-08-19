package org.example.petjari.batch.facility;

import java.math.BigDecimal;
import lombok.Builder;
import lombok.Getter;

/** disabled_facilities 한 행에 대응하는 정규화 도메인 아이템. */
@Getter
@Builder
public class DisabledFacility {

  private String wfcltId;
  private String name;
  private String facilityType;
  private String address;
  private boolean operating;
  private BigDecimal latitude;
  private BigDecimal longitude;
}
