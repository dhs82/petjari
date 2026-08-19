package org.example.petjari.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.NewsArticle;
import org.example.petjari.repository.NewsRepository;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NewsService {

  private final NewsRepository newsRepository;

  public List<NewsArticle> search(String keyword) {
    return newsRepository.search(keyword);
  }
}
