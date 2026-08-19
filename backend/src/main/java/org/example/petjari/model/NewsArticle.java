package org.example.petjari.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NewsArticle {
  private long id;
  private String title;
  private String press;
  private String link;
  private String imageUrl;
}
