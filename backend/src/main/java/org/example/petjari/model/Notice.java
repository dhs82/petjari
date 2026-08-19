package org.example.petjari.model;

import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Notice {
  private long id;
  private String title;
  private String content;
  private String category;
  private int views;
  private LocalDate date;
}
