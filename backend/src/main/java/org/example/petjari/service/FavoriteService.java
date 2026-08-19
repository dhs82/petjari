package org.example.petjari.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.Property;
import org.example.petjari.repository.FavoriteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FavoriteService {

  private final FavoriteRepository favoriteRepository;

  @Transactional(readOnly = true)
  public List<Long> findPropertyIds(long userId) {
    return favoriteRepository.findPropertyIdsByUserId(userId);
  }

  @Transactional(readOnly = true)
  public List<Property> findProperties(long userId) {
    return favoriteRepository.findPropertiesByUserId(userId);
  }

  @Transactional
  public boolean add(long userId, long propertyId) {
    if (!favoriteRepository.existsAvailableProperty(propertyId)) {
      throw new IllegalArgumentException("판매중 매물만 관심매물로 등록할 수 있습니다.");
    }
    if (favoriteRepository.exists(userId, propertyId)) {
      return false;
    }
    favoriteRepository.add(userId, propertyId);
    return true;
  }

  @Transactional
  public void delete(long userId, long propertyId) {
    favoriteRepository.delete(userId, propertyId);
  }
}
