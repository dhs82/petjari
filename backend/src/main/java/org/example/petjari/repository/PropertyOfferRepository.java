package org.example.petjari.repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.example.petjari.mapper.PropertyOfferMapper;
import org.example.petjari.repository.support.RowMap;
import org.springframework.stereotype.Repository;

@Repository
public class PropertyOfferRepository {

  private final PropertyOfferMapper mapper;

  public PropertyOfferRepository(PropertyOfferMapper mapper) {
    this.mapper = mapper;
  }

  public List<Map<String, Object>> availableForAgent(long agentUserId, int limit) {
    int safeLimit = Math.max(1, Math.min(limit, 200));
    return mapper.availableForAgent(agentUserId, safeLimit).stream()
        .map(RowMap::lowercaseKeys)
        .toList();
  }

  public List<Map<String, Object>> sentByAgent(long agentUserId) {
    return mapper.sentByAgent(agentUserId).stream().map(RowMap::lowercaseKeys).toList();
  }

  /** 매물 주인(집주인) user id. 삭제된 매물이면 empty. 제안 도착 알림 대상. */
  public Optional<Long> findPropertyOwnerUserId(long propertyId) {
    return mapper.findPropertyOwnerUserId(propertyId).stream().findFirst();
  }

  /** 제안 가능 매물 행을 현재 트랜잭션 종료까지 잠그고 소유자 id를 반환한다. */
  public Optional<Long> lockOfferablePropertyOwner(long propertyId) {
    return mapper.lockOfferablePropertyOwner(propertyId).stream().findFirst();
  }

  public boolean upsertPending(
      long agentUserId,
      long propertyId,
      long offerAmount,
      Long monthlyRent,
      Double brokerageFeeRate,
      String petPolicyVisit,
      String message) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("agentUserId", agentUserId);
    params.put("propertyId", propertyId);
    params.put("offerAmount", offerAmount);
    params.put("monthlyRent", monthlyRent);
    params.put("brokerageFeeRate", brokerageFeeRate);
    params.put("petPolicyVisit", petPolicyVisit);
    params.put("message", message);
    return mapper.upsertPending(params) > 0;
  }

  public List<Map<String, Object>> ownerProperties(long ownerUserId) {
    return mapper.ownerProperties(ownerUserId).stream().map(RowMap::lowercaseKeys).toList();
  }

  public boolean ownsProperty(long propertyId, long ownerUserId) {
    return mapper.countOwnedProperty(propertyId, ownerUserId) > 0;
  }

  public List<Map<String, Object>> offersForProperty(long propertyId) {
    return mapper.offersForProperty(propertyId).stream().map(RowMap::lowercaseKeys).toList();
  }

  public Optional<Long> findOwnedPropertyId(long offerId, long ownerUserId) {
    return mapper.findOwnedPropertyId(offerId, ownerUserId).stream().findFirst();
  }

  public boolean selectOffer(long ownerUserId, long offerId) {
    Optional<Long> propertyId = findOwnedPropertyId(offerId, ownerUserId);
    if (propertyId.isEmpty()) {
      return false;
    }

    long ownedPropertyId = propertyId.get();
    int claimedRows = mapper.claimPropertyForSelection(ownedPropertyId, offerId, ownerUserId);
    if (claimedRows == 0) {
      return false;
    }
    if (claimedRows != 1) {
      throw new IllegalStateException("제안 선택을 위한 매물 상태 변경에 실패했습니다.");
    }

    int selectedRows = mapper.selectPendingOffer(ownedPropertyId, offerId, ownerUserId);
    if (selectedRows != 1) {
      throw new IllegalStateException("대기 중 제안 선택에 실패했습니다.");
    }
    mapper.rejectOtherPendingOffers(ownedPropertyId, offerId, ownerUserId);
    return true;
  }

  public boolean rejectOffer(long ownerUserId, long offerId) {
    return mapper.rejectPendingOffer(offerId, ownerUserId) == 1;
  }

  public int closePendingRelatedToUser(long userId) {
    return mapper.closePendingRelatedToUser(userId);
  }
}
