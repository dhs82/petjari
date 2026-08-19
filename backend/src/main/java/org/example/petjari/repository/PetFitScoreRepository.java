package org.example.petjari.repository;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.example.petjari.mapper.PetFitScoreMapper;
import org.example.petjari.model.CategoryScores;
import org.example.petjari.model.FacilityCounts;
import org.example.petjari.model.PetFitWeights;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.model.ScoredProperty;
import org.example.petjari.repository.support.RowMap;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

@Repository
public class PetFitScoreRepository {

  private final PetFitScoreMapper mapper;

  public PetFitScoreRepository(PetFitScoreMapper mapper) {
    this.mapper = mapper;
  }

  public record StoredScore(CategoryScores categories, String calculatedAt) {}

  public Optional<double[]> findCoordinates(long propertyId) {
    return mapper.findCoordinates(propertyId).stream()
        .map(
            row -> {
              Double lat = RowMap.doubleObject(row, "latitude");
              Double lng = RowMap.doubleObject(row, "longitude");
              return (lat == null || lng == null) ? null : new double[] {lat, lng};
            })
        .filter(java.util.Objects::nonNull)
        .findFirst();
  }

  public PropertyForm.PetPolicyInput findPetPolicy(long propertyId) {
    return mapper.findPetPolicy(propertyId).stream()
        .map(this::toPetPolicyInput)
        .findFirst()
        .orElse(
            new PropertyForm.PetPolicyInput(
                null, null, null, null, null, null, null, null, null, null, null, null));
  }

  public FacilityCounts countNearby(double lat, double lng, double radiusKm) {
    double latDelta = radiusKm / 111.32;
    double lngDelta = radiusKm / (111.32 * Math.max(Math.cos(Math.toRadians(lat)), 1e-6));
    Map<String, Integer> byType = new HashMap<>();
    try {
      mapper
          .countNearby(
              lat - latDelta,
              lat + latDelta,
              lng - lngDelta,
              lng + lngDelta,
              lat,
              lng,
              radiusKm * 1000.0)
          .forEach(
              row -> byType.put(RowMap.string(row, "facility_type"), RowMap.intValue(row, "cnt")));
    } catch (DataAccessException e) {
      return new FacilityCounts(0, 0, 0, 0, 0);
    }
    return new FacilityCounts(
        byType.getOrDefault("VETERINARY", 0),
        byType.getOrDefault("WALKING_PARK", 0),
        byType.getOrDefault("CONVENIENCE", 0),
        byType.getOrDefault("PET_SERVICE", 0),
        byType.getOrDefault("SUBWAY", 0));
  }

  public void saveScores(
      long propertyId,
      CategoryScores scores,
      double defaultTotal,
      String grade,
      String detailJson) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("propertyId", propertyId);
    params.put("total", defaultTotal);
    params.put("access", scores.access());
    params.put("petMobilitySafety", scores.petMobilitySafety());
    params.put("veterinary", scores.veterinary());
    params.put("walkingParks", scores.walkingParks());
    params.put("dailyConvenience", scores.dailyConvenience());
    params.put("petServices", scores.petServices());
    params.put("transit", scores.transit());
    params.put("grade", grade);
    params.put("detail", detailJson);
    mapper.saveScores(params);
  }

  public Optional<StoredScore> findScores(long propertyId) {
    return mapper.findScores(propertyId).stream()
        .map(
            row ->
                new StoredScore(
                    new CategoryScores(
                        RowMap.doubleObject(row, "access_score"),
                        RowMap.doubleObject(row, "pet_mobility_safety_score"),
                        RowMap.doubleObject(row, "veterinary_score"),
                        RowMap.doubleObject(row, "walking_parks_score"),
                        RowMap.doubleObject(row, "daily_convenience_score"),
                        RowMap.doubleObject(row, "pet_services_score"),
                        RowMap.doubleObject(row, "transit_score")),
                    RowMap.timestampString(row, "calculated_at")))
        .findFirst();
  }

  public List<Long> findActivePropertyIds() {
    return mapper.findActivePropertyIds();
  }

  public PetFitWeights findWeights(long userId) {
    return mapper.findWeights(userId).stream()
        .map(
            row ->
                new PetFitWeights(
                    RowMap.intValue(row, "access_weight"),
                    RowMap.intValue(row, "pet_mobility_safety_weight"),
                    RowMap.intValue(row, "veterinary_weight"),
                    RowMap.intValue(row, "walking_parks_weight"),
                    RowMap.intValue(row, "daily_convenience_weight"),
                    RowMap.intValue(row, "pet_services_weight"),
                    RowMap.intValue(row, "transit_weight")))
        .findFirst()
        .orElse(PetFitWeights.DEFAULT);
  }

  public void saveWeights(long userId, PetFitWeights weights) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("userId", userId);
    params.put("access", weights.access());
    params.put("petMobilitySafety", weights.petMobilitySafety());
    params.put("veterinary", weights.veterinary());
    params.put("walkingParks", weights.walkingParks());
    params.put("dailyConvenience", weights.dailyConvenience());
    params.put("petServices", weights.petServices());
    params.put("transit", weights.transit());
    mapper.saveWeights(params);
  }

  public List<ScoredProperty> findScoredProperties(
      String sido, String sigungu, String eupmyeondong, int limit) {
    int safeLimit = Math.max(1, Math.min(limit, 500));
    return mapper
        .findScoredProperties(
            trimToNull(sido), trimToNull(sigungu), trimToNull(eupmyeondong), safeLimit)
        .stream()
        .map(this::toScoredProperty)
        .toList();
  }

  public List<ScoredProperty> findScoredDeals(
      String sidoCode, String sigunguCode, String eupmyeondong, int limit) {
    int safeLimit = Math.max(1, Math.min(limit, 500));
    try {
      return mapper
          .findScoredDeals(
              trimToNull(sidoCode), trimToNull(sigunguCode), trimToNull(eupmyeondong), safeLimit)
          .stream()
          .map(this::toScoredDeal)
          .toList();
    } catch (DataAccessException e) {
      return List.of();
    }
  }

  private PropertyForm.PetPolicyInput toPetPolicyInput(Map<String, Object> row) {
    return new PropertyForm.PetPolicyInput(
        RowMap.booleanObject(row, "pet_allowed"),
        parsePetTypes(RowMap.string(row, "allowed_pet_types")),
        RowMap.string(row, "max_pet_size"),
        RowMap.intObject(row, "max_pet_count"),
        RowMap.longObject(row, "extra_deposit"),
        effectiveElevator(row),
        RowMap.booleanObject(row, "has_safety_gate"),
        RowMap.booleanObject(row, "has_non_slip_floor"),
        RowMap.booleanObject(row, "has_balcony_safety"),
        RowMap.booleanObject(row, "has_pet_wash_station"),
        RowMap.booleanObject(row, "has_soundproofing"),
        RowMap.string(row, "note"));
  }

  private ScoredProperty toScoredProperty(Map<String, Object> row) {
    String calculatedAt = RowMap.timestampString(row, "calculated_at");
    Boolean petAllowed = RowMap.booleanObject(row, "pet_allowed");
    CategoryScores categories =
        Boolean.FALSE.equals(petAllowed)
            ? new CategoryScores(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
            : scores(row);
    return new ScoredProperty(
        RowMap.longValue(row, "id"),
        ScoredProperty.SOURCE_PROPERTY,
        RowMap.string(row, "title"),
        RowMap.string(row, "address"),
        RowMap.string(row, "trade_type"),
        RowMap.string(row, "property_type"),
        RowMap.longObject(row, "deposit_amount"),
        RowMap.longObject(row, "monthly_rent"),
        RowMap.longObject(row, "sale_amount"),
        RowMap.doubleObject(row, "latitude"),
        RowMap.doubleObject(row, "longitude"),
        calculatedAt != null,
        policyCompatibility(petAllowed),
        categories,
        calculatedAt);
  }

  private ScoredProperty toScoredDeal(Map<String, Object> row) {
    CategoryScores categories =
        new CategoryScores(
            null,
            null,
            RowMap.doubleObject(row, "veterinary_score"),
            RowMap.doubleObject(row, "walking_parks_score"),
            RowMap.doubleObject(row, "daily_convenience_score"),
            RowMap.doubleObject(row, "pet_services_score"),
            RowMap.doubleObject(row, "transit_score"));
    String area = areaSuffix(RowMap.object(row, "exclusive_area_m2"));
    String address =
        (RowMap.string(row, "umd_name") == null ? "" : RowMap.string(row, "umd_name"))
            + (RowMap.string(row, "jibun") == null ? "" : " " + RowMap.string(row, "jibun"));
    boolean scored = RowMap.object(row, "total_score") != null;
    String dealType = RowMap.string(row, "deal_type");
    boolean rent = dealType != null && dealType.endsWith("RENT");
    Long amount = RowMap.longObject(row, "deal_amount");
    Long monthly = RowMap.longObject(row, "monthly_rent");
    String tradeType =
        rent ? ((monthly == null || monthly == 0L) ? "JEONSE" : "MONTHLY_RENT") : "SALE";
    String propertyType = dealType != null && dealType.startsWith("RH") ? "ROW_HOUSE" : "APARTMENT";
    return new ScoredProperty(
        RowMap.longValue(row, "id"),
        ScoredProperty.SOURCE_DEAL,
        RowMap.string(row, "apt_name") + area,
        address,
        tradeType,
        propertyType,
        rent ? amount : null,
        rent ? monthly : null,
        rent ? null : amount,
        RowMap.doubleObject(row, "latitude"),
        RowMap.doubleObject(row, "longitude"),
        scored,
        "UNKNOWN",
        categories,
        null);
  }

  private String policyCompatibility(Boolean petAllowed) {
    if (petAllowed == null) {
      return "UNKNOWN";
    }
    return petAllowed ? "COMPATIBLE" : "INCOMPATIBLE";
  }

  private CategoryScores scores(Map<String, Object> row) {
    return new CategoryScores(
        RowMap.doubleObject(row, "access_score"),
        RowMap.doubleObject(row, "pet_mobility_safety_score"),
        RowMap.doubleObject(row, "veterinary_score"),
        RowMap.doubleObject(row, "walking_parks_score"),
        RowMap.doubleObject(row, "daily_convenience_score"),
        RowMap.doubleObject(row, "pet_services_score"),
        RowMap.doubleObject(row, "transit_score"));
  }

  private Boolean effectiveElevator(Map<String, Object> row) {
    Integer official = RowMap.intObject(row, "official_elevator_count");
    if (official != null) {
      return official > 0;
    }
    return RowMap.booleanObject(row, "has_elevator");
  }

  private List<String> parsePetTypes(String value) {
    if (!StringUtils.hasText(value)) {
      return List.of();
    }
    return java.util.Arrays.stream(value.split(","))
        .map(String::trim)
        .filter(StringUtils::hasText)
        .distinct()
        .toList();
  }

  private String areaSuffix(Object value) {
    if (value == null) {
      return "";
    }
    if (value instanceof BigDecimal decimal) {
      return " " + decimal.stripTrailingZeros().toPlainString() + "㎡";
    }
    return " " + value + "㎡";
  }

  private String trimToNull(String value) {
    return StringUtils.hasText(value) ? value.trim() : null;
  }
}
