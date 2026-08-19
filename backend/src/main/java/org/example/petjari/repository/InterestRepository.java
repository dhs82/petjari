package org.example.petjari.repository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.example.petjari.model.InterestArea;
import org.springframework.stereotype.Repository;

@Repository
public class InterestRepository {
  private final Map<String, List<InterestArea>> interestsByUser = new ConcurrentHashMap<>();
  private final AtomicLong sequence = new AtomicLong(1L);

  public List<InterestArea> findByUserId(String userId) {
    return interestsByUser.getOrDefault(userId, List.of()).stream()
        .sorted(Comparator.comparingLong(InterestArea::getId))
        .map(this::copy)
        .toList();
  }

  public boolean add(
      String userId,
      String sidoCode,
      String sidoName,
      String gugunCode,
      String gugunName,
      String dongCode,
      String dongName) {
    List<InterestArea> interests =
        interestsByUser.computeIfAbsent(userId, key -> new ArrayList<>());
    synchronized (interests) {
      boolean duplicate =
          interests.stream()
              .anyMatch(
                  item ->
                      item.getSidoCode().equals(sidoCode)
                          && item.getGugunCode().equals(gugunCode)
                          && item.getDongCode().equals(dongCode));
      if (duplicate) {
        return false;
      }
      interests.add(
          new InterestArea(
              sequence.getAndIncrement(),
              userId,
              sidoCode,
              sidoName,
              gugunCode,
              gugunName,
              dongCode,
              dongName));
      return true;
    }
  }

  public void delete(String userId, long interestId) {
    List<InterestArea> interests = interestsByUser.get(userId);
    if (interests == null) {
      return;
    }
    synchronized (interests) {
      interests.removeIf(item -> item.getId() == interestId);
    }
  }

  public void deleteAllByUserId(String userId) {
    interestsByUser.remove(userId);
  }

  private InterestArea copy(InterestArea interestArea) {
    return new InterestArea(
        interestArea.getId(),
        interestArea.getUserId(),
        interestArea.getSidoCode(),
        interestArea.getSidoName(),
        interestArea.getGugunCode(),
        interestArea.getGugunName(),
        interestArea.getDongCode(),
        interestArea.getDongName());
  }
}
