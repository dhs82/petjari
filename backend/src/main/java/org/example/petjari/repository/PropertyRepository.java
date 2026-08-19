package org.example.petjari.repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.example.petjari.mapper.PropertyMapper;
import org.example.petjari.model.AdminProperty;
import org.example.petjari.model.ManagedProperty;
import org.example.petjari.model.Property;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.model.PropertyOption;
import org.example.petjari.model.PropertyRegistrant;
import org.example.petjari.repository.support.RowMap;
import org.example.petjari.util.PublicNameMasker;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

@Repository
public class PropertyRepository {

  private static final int MAX_LIMIT = 1000;

  private final PropertyMapper mapper;

  public PropertyRepository(PropertyMapper mapper) {
    this.mapper = mapper;
  }

  public List<Property> findForMap(
      String sido, String sigungu, String eupmyeondong, Boolean sold, int limit) {
    int safeLimit = Math.max(1, Math.min(limit, MAX_LIMIT));
    return mapper
        .findForMap(
            trimToNull(sido), trimToNull(sigungu), trimToNull(eupmyeondong), sold, safeLimit)
        .stream()
        .map(this::toProperty)
        .toList();
  }

  public Optional<Property> findById(long id) {
    return mapper.findById(id).stream().map(this::toProperty).findFirst();
  }

  public List<Property> findRecentViewedByUserId(long userId, int limit) {
    int safeLimit = Math.max(1, Math.min(limit, 30));
    return mapper.findRecentViewedByUserId(userId, safeLimit).stream()
        .map(this::toProperty)
        .toList();
  }

  public List<ManagedProperty.Summary> findManagedByAgentUserId(long agentUserId) {
    return mapper.findManagedByAgentUserId(agentUserId).stream()
        .map(this::toManagedSummary)
        .toList();
  }

  public Optional<ManagedProperty.Detail> findManagedById(long id, long agentUserId) {
    return mapper.findManagedById(id, agentUserId).stream().map(this::toManagedDetail).findFirst();
  }

  public List<AdminProperty.Summary> findAdminManaged(String status) {
    String normalizedStatus =
        status == null || status.isBlank() ? null : status.trim().toUpperCase();
    return mapper.findAdminManaged(normalizedStatus).stream().map(this::toAdminSummary).toList();
  }

  public int updateAdminStatus(long propertyId, String status, String rejectionReason) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("id", propertyId);
    params.put("status", status);
    params.put("rejectionReason", trimToNull(rejectionReason));
    return mapper.updateAdminStatus(params);
  }

  public long findOrCreateRegion(PropertyForm.RegionSelection region) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("dongCode", trimToNull(region.dongCode()));
    params.put("sido", trimToNull(region.sidoName()));
    params.put("sigungu", trimToNull(region.sigunguName()));
    params.put("dongName", trimToNull(region.dongName()));

    List<Long> existing = mapper.findRegionId(params);
    if (!existing.isEmpty()) {
      return existing.get(0);
    }

    mapper.insertRegion(params);
    return generatedId(params);
  }

  public long create(
      long agentUserId,
      long regionId,
      PropertyForm.Request request,
      String listingType,
      String requestedConditions) {
    boolean byOwner = "BY_OWNER".equals(listingType);
    Map<String, Object> params = propertyParams(request);
    params.put("agentUserId", agentUserId);
    params.put("regionId", regionId);
    params.put("listingType", byOwner ? "BY_OWNER" : "BY_AGENT");
    params.put("acceptingOffers", byOwner);
    params.put("requestedConditions", requestedConditions);
    params.put("sold", Boolean.TRUE.equals(request.sold()));
    mapper.create(params);
    return generatedId(params);
  }

  public void update(long propertyId, long regionId, PropertyForm.Request request) {
    Map<String, Object> params = propertyParams(request);
    params.put("id", propertyId);
    params.put("regionId", regionId);
    params.put("sold", Boolean.TRUE.equals(request.sold()));
    mapper.update(params);
  }

  public void replaceImages(long propertyId, List<PropertyForm.ImageInput> images) {
    mapper.deleteImages(propertyId);
    if (images == null || images.isEmpty()) {
      return;
    }

    int order = 0;
    for (PropertyForm.ImageInput image : images) {
      if (!StringUtils.hasText(image.imageUrl())) {
        continue;
      }
      Map<String, Object> params = new LinkedHashMap<>();
      params.put("propertyId", propertyId);
      params.put("imageUrl", image.imageUrl().trim());
      params.put(
          "imageType",
          StringUtils.hasText(image.imageType()) ? image.imageType().trim() : "GENERAL");
      params.put("sortOrder", image.sortOrder() == null ? order : Math.max(0, image.sortOrder()));
      params.put("distorted", image.distorted());
      mapper.insertImage(params);
      order++;
    }
  }

  public void replacePetPolicy(long propertyId, PropertyForm.PetPolicyInput petPolicy) {
    mapper.deletePetPolicy(propertyId);
    PropertyForm.PetPolicyInput safe =
        petPolicy == null
            ? new PropertyForm.PetPolicyInput(
                null, null, null, null, null, null, null, null, null, null, null, null)
            : petPolicy;

    Map<String, Object> params = new LinkedHashMap<>();
    params.put("propertyId", propertyId);
    params.put("petAllowed", safe.petAllowed());
    params.put("allowedPetTypes", joinPetTypes(safe.allowedPetTypes()));
    params.put("maxPetSize", trimToNull(safe.maxPetSize()));
    params.put("maxPetCount", safe.maxPetCount());
    params.put("extraDeposit", safe.extraDeposit());
    params.put("hasElevator", safe.hasElevator());
    params.put("hasSafetyGate", safe.hasSafetyGate());
    params.put("hasNonSlipFloor", safe.hasNonSlipFloor());
    params.put("hasBalconySafety", safe.hasBalconySafety());
    params.put("hasPetWashStation", safe.hasPetWashStation());
    params.put("hasSoundproofing", safe.hasSoundproofing());
    params.put("note", trimToNull(safe.note()));
    mapper.insertPetPolicy(params);
  }

  public void replaceOptions(long propertyId, List<PropertyForm.OptionInput> options) {
    mapper.deleteOptions(propertyId);
    if (options == null || options.isEmpty()) {
      return;
    }

    Set<String> seen = new HashSet<>();
    for (PropertyForm.OptionInput option : options) {
      if (option == null) {
        continue;
      }
      Optional<PropertyOption> resolved = PropertyOption.from(option.optionType());
      if (resolved.isEmpty() || !seen.add(resolved.get().name())) {
        continue;
      }
      boolean aiDetected = "AI_DETECTED".equals(option.source());
      Map<String, Object> params = new LinkedHashMap<>();
      params.put("propertyId", propertyId);
      params.put("optionType", resolved.get().name());
      params.put("source", aiDetected ? "AI_DETECTED" : "USER_MANUAL");
      params.put("confidence", aiDetected ? clampConfidence(option.confidence()) : null);
      mapper.insertOption(params);
    }
  }

  public List<PropertyForm.OptionInput> findOptions(long propertyId) {
    return mapper.findOptions(propertyId).stream()
        .map(
            row ->
                new PropertyForm.OptionInput(
                    RowMap.string(row, "option_type"),
                    RowMap.string(row, "source"),
                    RowMap.doubleObject(row, "confidence")))
        .toList();
  }

  public Optional<PropertyRegistrant> findRegistrant(long propertyId) {
    return mapper.findRegistrant(propertyId).stream().map(this::toRegistrant).findFirst();
  }

  private PropertyRegistrant toRegistrant(Map<String, Object> row) {
    // 등록자 유형은 listing_type으로 판단한다(중개사무소 프로필 유무와 무관).
    String listingType = RowMap.string(row, "listing_type");
    String name = RowMap.string(row, "user_name");
    if ("BY_AGENT".equals(listingType)) {
      // 중개사 등록. agent_profiles가 있으면 사무소 정보를, 없으면 office* 가 null로 내려간다.
      return new PropertyRegistrant(
          "AGENT",
          name,
          RowMap.booleanValue(row, "verified"),
          RowMap.string(row, "office_name"),
          RowMap.string(row, "business_registration_no"),
          RowMap.string(row, "realtor_license_no"),
          RowMap.string(row, "office_phone"),
          RowMap.string(row, "office_address"));
    }
    // 집주인 직접 등록(BY_OWNER): 공개 응답에서는 이름을 마스킹하고 연락은 채팅으로 유도한다.
    String ownerName = PublicNameMasker.mask(name, "개인 등록자");
    return new PropertyRegistrant("OWNER", ownerName, false, null, null, null, null, null);
  }

  public int softDelete(long propertyId) {
    return mapper.softDelete(propertyId);
  }

  public int closeOwnedListings(long ownerUserId) {
    return mapper.closeOwnedListings(ownerUserId);
  }

  public List<PropertyForm.ImageInput> findImages(long propertyId) {
    return mapper.findImages(propertyId).stream()
        .map(
            row ->
                new PropertyForm.ImageInput(
                    RowMap.string(row, "image_url"),
                    RowMap.string(row, "image_type"),
                    RowMap.intValue(row, "sort_order"),
                    RowMap.booleanObject(row, "is_aspect_distorted")))
        .toList();
  }

  private ManagedProperty.Detail toManagedDetail(Map<String, Object> row) {
    long propertyId = RowMap.longValue(row, "id");
    return new ManagedProperty.Detail(
        propertyId,
        new PropertyForm.RegionSelection(
            null,
            RowMap.string(row, "sido"),
            null,
            RowMap.string(row, "sigungu"),
            RowMap.string(row, "legal_dong_code"),
            RowMap.string(row, "eupmyeondong")),
        RowMap.string(row, "title"),
        RowMap.string(row, "description"),
        RowMap.string(row, "property_type"),
        RowMap.string(row, "trade_type"),
        RowMap.string(row, "listing_type"),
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
        dateString(RowMap.object(row, "available_from")),
        RowMap.string(row, "rejection_reason"),
        findImages(propertyId),
        findPetPolicy(propertyId),
        findOptions(propertyId));
  }

  private PropertyForm.PetPolicyInput findPetPolicy(long propertyId) {
    return mapper.findPetPolicy(propertyId).stream()
        .map(this::petPolicyFromRow)
        .findFirst()
        .orElse(
            new PropertyForm.PetPolicyInput(
                null, null, null, null, null, null, null, null, null, null, null, null));
  }

  private Map<String, Object> propertyParams(PropertyForm.Request request) {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("title", trimToNull(request.title()));
    params.put("description", trimToNull(request.description()));
    params.put("propertyType", trimToNull(request.propertyType()));
    params.put("tradeType", trimToNull(request.tradeType()));
    params.put("address", trimToNull(request.address()));
    params.put("addressDetail", trimToNull(request.addressDetail()));
    params.put("latitude", request.latitude());
    params.put("longitude", request.longitude());
    params.put("depositAmount", request.depositAmount());
    params.put("monthlyRent", request.monthlyRent());
    params.put("saleAmount", request.saleAmount());
    params.put("maintenanceFee", request.maintenanceFee());
    params.put("areaM2", request.areaM2());
    params.put("floor", request.floor());
    params.put("totalFloors", request.totalFloors());
    params.put("roomCount", request.roomCount());
    params.put("bathroomCount", request.bathroomCount());
    params.put("availableFrom", parseDate(request.availableFrom()));
    return params;
  }

  private Property toProperty(Map<String, Object> row) {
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
        petPolicyFromRow(row),
        RowMap.timestampString(row, "created_at"));
  }

  private PropertyForm.PetPolicyInput petPolicyFromRow(Map<String, Object> row) {
    return new PropertyForm.PetPolicyInput(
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
        RowMap.string(row, "note"));
  }

  private ManagedProperty.Summary toManagedSummary(Map<String, Object> row) {
    return new ManagedProperty.Summary(
        RowMap.longValue(row, "id"),
        RowMap.string(row, "title"),
        RowMap.string(row, "property_type"),
        RowMap.string(row, "trade_type"),
        RowMap.string(row, "listing_type"),
        RowMap.string(row, "status"),
        RowMap.booleanValue(row, "is_sold"),
        RowMap.string(row, "address"),
        RowMap.longObject(row, "deposit_amount"),
        RowMap.longObject(row, "monthly_rent"),
        RowMap.longObject(row, "sale_amount"),
        RowMap.string(row, "thumbnail_url"),
        RowMap.string(row, "rejection_reason"),
        RowMap.timestampString(row, "created_at"),
        RowMap.timestampString(row, "updated_at"));
  }

  private AdminProperty.Summary toAdminSummary(Map<String, Object> row) {
    return new AdminProperty.Summary(
        RowMap.longValue(row, "id"),
        RowMap.string(row, "title"),
        RowMap.string(row, "property_type"),
        RowMap.string(row, "trade_type"),
        RowMap.string(row, "status"),
        RowMap.booleanValue(row, "is_sold"),
        RowMap.string(row, "address"),
        regionName(row),
        RowMap.string(row, "agent_name"),
        RowMap.string(row, "agent_email"),
        RowMap.longObject(row, "deposit_amount"),
        RowMap.longObject(row, "monthly_rent"),
        RowMap.longObject(row, "sale_amount"),
        RowMap.string(row, "thumbnail_url"),
        RowMap.string(row, "rejection_reason"),
        RowMap.timestampString(row, "created_at"),
        RowMap.timestampString(row, "updated_at"));
  }

  private String regionName(Map<String, Object> row) {
    StringBuilder value = new StringBuilder();
    appendRegionPart(value, RowMap.string(row, "sido"));
    appendRegionPart(value, RowMap.string(row, "sigungu"));
    appendRegionPart(value, RowMap.string(row, "eupmyeondong"));
    return value.isEmpty() ? "-" : value.toString();
  }

  private void appendRegionPart(StringBuilder value, String part) {
    if (!StringUtils.hasText(part)) {
      return;
    }
    if (!value.isEmpty()) {
      value.append(" ");
    }
    value.append(part);
  }

  private static Double clampConfidence(Double confidence) {
    if (confidence == null) {
      return null;
    }
    return Math.max(0.0, Math.min(1.0, confidence));
  }

  private static String trimToNull(String value) {
    return StringUtils.hasText(value) ? value.trim() : null;
  }

  private static String joinPetTypes(List<String> types) {
    if (types == null || types.isEmpty()) {
      return null;
    }
    String joined =
        types.stream()
            .filter(StringUtils::hasText)
            .map(value -> value.trim().toUpperCase(java.util.Locale.ROOT))
            .distinct()
            .collect(java.util.stream.Collectors.joining(","));
    return joined.isBlank() ? null : joined;
  }

  private static List<String> splitPetTypes(String value) {
    if (!StringUtils.hasText(value)) {
      return List.of();
    }
    return java.util.Arrays.stream(value.split(","))
        .map(String::trim)
        .filter(StringUtils::hasText)
        .distinct()
        .toList();
  }

  private static Date parseDate(String value) {
    return StringUtils.hasText(value) ? Date.valueOf(LocalDate.parse(value.trim())) : null;
  }

  private static long generatedId(Map<String, Object> params) {
    Object id = params.get("id");
    if (id instanceof Number number) {
      return number.longValue();
    }
    throw new IllegalStateException("Generated key not returned.");
  }

  private static String dateString(Object value) {
    if (value == null) {
      return null;
    }
    if (value instanceof LocalDate date) {
      return date.toString();
    }
    if (value instanceof Date date) {
      return date.toLocalDate().toString();
    }
    if (value instanceof java.util.Date date) {
      return new Date(date.getTime()).toLocalDate().toString();
    }
    return value.toString();
  }
}
