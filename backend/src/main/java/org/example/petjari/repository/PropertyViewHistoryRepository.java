package org.example.petjari.repository;

import java.util.List;
import org.example.petjari.mapper.PropertyViewHistoryMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

@Repository
public class PropertyViewHistoryRepository {

  private final PropertyViewHistoryMapper propertyViewHistoryMapper;

  public PropertyViewHistoryRepository(PropertyViewHistoryMapper propertyViewHistoryMapper) {
    this.propertyViewHistoryMapper = propertyViewHistoryMapper;
  }

  public void save(long userId, long propertyId) {
    int updated = propertyViewHistoryMapper.updateViewedAt(userId, propertyId);
    if (updated > 0) {
      return;
    }

    try {
      propertyViewHistoryMapper.insert(userId, propertyId);
    } catch (DuplicateKeyException e) {
      propertyViewHistoryMapper.updateViewedAt(userId, propertyId);
    }
  }

  public void keepLatest(long userId, int keepLimit) {
    List<Long> keepIds = propertyViewHistoryMapper.findLatestIds(userId, keepLimit);

    if (keepIds.isEmpty()) {
      return;
    }

    propertyViewHistoryMapper.deleteExcept(userId, keepIds);
  }
}
