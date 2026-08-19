package org.example.petjari.repository;

import java.util.List;
import java.util.Map;
import org.example.petjari.mapper.RecommendationMapper;
import org.example.petjari.model.CategoryScores;
import org.example.petjari.model.Property;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.model.RecommendationCandidate;
import org.example.petjari.repository.support.RowMap;
import org.springframework.stereotype.Repository;

@Repository
public class RecommendationRepository {

  private static final int MAX_CANDIDATES = 500;

  private final RecommendationMapper recommendationMapper;

  public RecommendationRepository(RecommendationMapper recommendationMapper) {
    this.recommendationMapper = recommendationMapper;
  }

  public List<RecommendationCandidate> findCandidates(int limit, String tradeType) {
    int safeLimit = Math.max(1, Math.min(limit, MAX_CANDIDATES));
    return recommendationMapper.findCandidates(safeLimit, tradeType).stream()
        .map(this::mapCandidate)
        .toList();
  }

  private RecommendationCandidate mapCandidate(Map<String, Object> row) {
    return new RecommendationCandidate(
        mapProperty(row),
        RowMap.timestampString(row, "calculated_at") != null,
        new CategoryScores(
            RowMap.doubleObject(row, "access_score"),
            RowMap.doubleObject(row, "pet_mobility_safety_score"),
            RowMap.doubleObject(row, "veterinary_score"),
            RowMap.doubleObject(row, "walking_parks_score"),
            RowMap.doubleObject(row, "daily_convenience_score"),
            RowMap.doubleObject(row, "pet_services_score"),
            RowMap.doubleObject(row, "transit_score")),
        RowMap.booleanObject(row, "pet_allowed"),
        splitPetTypes(RowMap.string(row, "allowed_pet_types")),
        RowMap.string(row, "max_pet_size"),
        RowMap.intObject(row, "max_pet_count"),
        RowMap.timestampString(row, "calculated_at"),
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
}
