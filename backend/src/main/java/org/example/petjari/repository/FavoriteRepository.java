package org.example.petjari.repository;

import java.util.List;
import java.util.Map;
import org.example.petjari.mapper.FavoriteMapper;
import org.example.petjari.model.Property;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.repository.support.RowMap;
import org.springframework.stereotype.Repository;

@Repository
public class FavoriteRepository {

  private final FavoriteMapper favoriteMapper;

  public FavoriteRepository(FavoriteMapper favoriteMapper) {
    this.favoriteMapper = favoriteMapper;
  }

  public List<Long> findPropertyIdsByUserId(long userId) {
    return favoriteMapper.findPropertyIdsByUserId(userId);
  }

  public List<Property> findPropertiesByUserId(long userId) {
    return favoriteMapper.findPropertiesByUserId(userId).stream().map(this::mapProperty).toList();
  }

  public boolean exists(long userId, long propertyId) {
    Integer count = favoriteMapper.countFavorite(userId, propertyId);
    return count != null && count > 0;
  }

  public boolean existsAvailableProperty(long propertyId) {
    Integer count = favoriteMapper.countAvailableProperty(propertyId);
    return count != null && count > 0;
  }

  public void add(long userId, long propertyId) {
    favoriteMapper.add(userId, propertyId);
  }

  public int delete(long userId, long propertyId) {
    return favoriteMapper.delete(userId, propertyId);
  }

  private Property mapProperty(Map<String, Object> row) {
    return new Property(
        RowMap.longValue(row, "id"),
        RowMap.string(row, "title"),
        RowMap.string(row, "description"),
        RowMap.string(row, "property_type"),
        RowMap.string(row, "trade_type"),
        RowMap.string(row, "status"),
        RowMap.booleanValue(row, "is_sold"),
        RowMap.string(row, "address"),
        RowMap.string(row, "address_detail"),
        RowMap.doubleObject(row, "latitude"),
        RowMap.doubleObject(row, "longitude"),
        RowMap.longObject(row, "deposit_amount"),
        RowMap.longObject(row, "monthly_rent"),
        RowMap.longObject(row, "sale_amount"),
        RowMap.longObject(row, "maintenance_fee"),
        RowMap.doubleObject(row, "area_m2"),
        RowMap.intObject(row, "floor"),
        RowMap.intObject(row, "total_floors"),
        RowMap.intObject(row, "room_count"),
        RowMap.intObject(row, "bathroom_count"),
        RowMap.string(row, "sido"),
        RowMap.string(row, "sigungu"),
        RowMap.string(row, "eupmyeondong"),
        RowMap.string(row, "thumbnail_url"),
        RowMap.longValue(row, "review_count"),
        RowMap.doubleObject(row, "pet_fit_score"),
        new PropertyForm.PetPolicyInput(
            RowMap.booleanObject(row, "pet_allowed"),
            splitPetTypes(RowMap.string(row, "allowed_pet_types")),
            RowMap.string(row, "max_pet_size"),
            RowMap.intObject(row, "max_pet_count"),
            RowMap.longObject(row, "extra_deposit"),
            RowMap.booleanObject(row, "has_elevator"),
            RowMap.booleanObject(row, "has_safety_gate"),
            RowMap.booleanObject(row, "has_non_slip_floor"),
            RowMap.booleanObject(row, "has_balcony_safety"),
            RowMap.booleanObject(row, "has_pet_wash_station"),
            RowMap.booleanObject(row, "has_soundproofing"),
            RowMap.string(row, "note")),
        RowMap.timestampString(row, "created_at"));
  }

  private List<String> splitPetTypes(String value) {
    if (value == null || value.isBlank()) {
      return List.of();
    }
    return java.util.Arrays.stream(value.split(","))
        .map(String::trim)
        .filter(type -> !type.isBlank())
        .distinct()
        .toList();
  }
}
