package org.example.petjari.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PropertyOfferMapper {

  List<Map<String, Object>> availableForAgent(
      @Param("agentUserId") long agentUserId, @Param("limit") int limit);

  List<Map<String, Object>> sentByAgent(@Param("agentUserId") long agentUserId);

  List<Long> lockOfferablePropertyOwner(@Param("propertyId") long propertyId);

  List<Long> findPropertyOwnerUserId(@Param("propertyId") long propertyId);

  int upsertPending(Map<String, Object> params);

  List<Map<String, Object>> ownerProperties(@Param("ownerUserId") long ownerUserId);

  int countOwnedProperty(
      @Param("propertyId") long propertyId, @Param("ownerUserId") long ownerUserId);

  List<Map<String, Object>> offersForProperty(@Param("propertyId") long propertyId);

  List<Long> findOwnedPropertyId(
      @Param("offerId") long offerId, @Param("ownerUserId") long ownerUserId);

  int claimPropertyForSelection(
      @Param("propertyId") long propertyId,
      @Param("offerId") long offerId,
      @Param("ownerUserId") long ownerUserId);

  int selectPendingOffer(
      @Param("propertyId") long propertyId,
      @Param("offerId") long offerId,
      @Param("ownerUserId") long ownerUserId);

  int rejectOtherPendingOffers(
      @Param("propertyId") long propertyId,
      @Param("offerId") long offerId,
      @Param("ownerUserId") long ownerUserId);

  int rejectPendingOffer(@Param("offerId") long offerId, @Param("ownerUserId") long ownerUserId);

  int closePendingRelatedToUser(@Param("userId") long userId);
}
