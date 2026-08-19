package org.example.petjari.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.Property;
import org.example.petjari.repository.PropertyRepository;
import org.example.petjari.repository.PropertyViewHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PropertyViewHistoryService {

  private static final int MAX_RECENT_PROPERTIES = 30;

  private final PropertyRepository propertyRepository;
  private final PropertyViewHistoryRepository propertyViewHistoryRepository;

  @Transactional(readOnly = true)
  public List<Property> findRecentProperties(long userId, int limit) {
    return propertyRepository.findRecentViewedByUserId(userId, normalizeLimit(limit));
  }

  @Transactional
  public void recordView(long userId, long propertyId) {
    if (propertyRepository.findById(propertyId).isEmpty()) {
      throw new IllegalArgumentException("매물을 찾을 수 없습니다.");
    }
    propertyViewHistoryRepository.save(userId, propertyId);
    propertyViewHistoryRepository.keepLatest(userId, MAX_RECENT_PROPERTIES);
  }

  private int normalizeLimit(int limit) {
    return Math.max(1, Math.min(limit, MAX_RECENT_PROPERTIES));
  }
}
