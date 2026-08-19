package org.example.petjari.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InterestArea {
  private long id;
  private String userId;
  private String sidoCode;
  private String sidoName;
  private String gugunCode;
  private String gugunName;
  private String dongCode;
  private String dongName;

  public String getDisplayName() {
    return String.join(" ", sidoName, gugunName, dongName);
  }
}
