package org.example.petjari.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EnvironmentItem {
  private String name;
  private double lat;
  private double lng;
  private String label;
  private String color;
  private String icon;
  private String detail;
}
