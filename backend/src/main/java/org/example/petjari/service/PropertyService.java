package org.example.petjari.service;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.AdminProperty;
import org.example.petjari.model.ManagedProperty;
import org.example.petjari.model.Property;
import org.example.petjari.model.PropertyForm;
import org.example.petjari.model.PropertyRegistrant;
import org.example.petjari.model.Region;
import org.example.petjari.repository.PropertyRepository;
import org.example.petjari.repository.RegionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** 매물 조회 및 등록/관리 서비스. */
@Service
@RequiredArgsConstructor
public class PropertyService {

  private static final Set<String> PROPERTY_STATUSES = Set.of("PENDING", "ACTIVE", "REJECTED");
  private static final Set<String> PET_TYPES = Set.of("DOG", "CAT", "OTHER");
  private static final Set<String> PET_SIZES = Set.of("SMALL", "MEDIUM", "LARGE", "ANY");
  private static final Set<String> IMAGE_TYPES = Set.of("GENERAL");

  private final PropertyRepository propertyRepository;
  private final RegionRepository regionRepository;
  private final AddressGeocodingService addressGeocodingService;
  private final PetFitScoreService petFitScoreService;
  private final PropertyImageUrlPolicy imageUrlPolicy;

  @Transactional(readOnly = true)
  public List<Property> findForMap(
      String sido, String sigungu, String eupmyeondong, Boolean sold, int limit) {
    return propertyRepository.findForMap(sido, sigungu, eupmyeondong, sold, limit);
  }

  @Transactional(readOnly = true)
  public Optional<Property> findById(long id) {
    return propertyRepository.findById(id);
  }

  @Transactional(readOnly = true)
  public Optional<List<PropertyForm.ImageInput>> findImages(long propertyId) {
    return propertyRepository
        .findById(propertyId)
        .map(property -> propertyRepository.findImages(propertyId));
  }

  @Transactional(readOnly = true)
  public Optional<List<PropertyForm.OptionInput>> findOptions(long propertyId) {
    return propertyRepository
        .findById(propertyId)
        .map(property -> propertyRepository.findOptions(propertyId));
  }

  @Transactional(readOnly = true)
  public Optional<PropertyRegistrant> findRegistrant(long propertyId) {
    return propertyRepository.findRegistrant(propertyId);
  }

  @Transactional(readOnly = true)
  public List<ManagedProperty.Summary> findManagedByAgentUserId(long agentUserId) {
    return propertyRepository.findManagedByAgentUserId(agentUserId);
  }

  @Transactional(readOnly = true)
  public Optional<ManagedProperty.Detail> findManagedById(long agentUserId, long propertyId) {
    return propertyRepository
        .findManagedById(propertyId, agentUserId)
        .map(detail -> enrichRegionCodes(detail));
  }

  @Transactional(readOnly = true)
  public List<AdminProperty.Summary> findAdminManaged(String status) {
    String normalizedStatus = normalizeOptionalStatus(status);
    return propertyRepository.findAdminManaged(normalizedStatus);
  }

  @Transactional
  public long create(long agentUserId, PropertyForm.Request request) {
    return create(agentUserId, request, "BY_AGENT", null);
  }

  /**
   * 매물 등록. listingType=BY_OWNER 면 집주인 직접 매물로 제안(역경매) 수신 상태가 된다. requestedConditions 는 집주인이 중개사에게 거는
   * 요청 조건(쉼표 구분, 예: "중개보수 할인,반려동물 정책 확인 방문").
   */
  @Transactional
  public long create(
      long agentUserId,
      PropertyForm.Request request,
      String listingType,
      String requestedConditions) {
    validateRequest(request);
    PropertyForm.Request resolvedRequest = resolveCoordinates(sanitize(request));
    long regionId = propertyRepository.findOrCreateRegion(resolvedRequest.region());
    long propertyId =
        propertyRepository.create(
            agentUserId, regionId, resolvedRequest, listingType, requestedConditions);
    propertyRepository.replaceImages(propertyId, resolvedRequest.images());
    propertyRepository.replacePetPolicy(propertyId, resolvedRequest.petPolicy());
    propertyRepository.replaceOptions(propertyId, resolvedRequest.options());
    petFitScoreService.recalculate(propertyId);
    return propertyId;
  }

  @Transactional
  public void update(long agentUserId, long propertyId, PropertyForm.Request request) {
    validateRequest(request);
    if (propertyRepository.findManagedById(propertyId, agentUserId).isEmpty()) {
      throw new IllegalArgumentException("수정할 매물을 찾을 수 없습니다.");
    }

    PropertyForm.Request resolvedRequest = resolveCoordinates(sanitize(request));
    long regionId = propertyRepository.findOrCreateRegion(resolvedRequest.region());
    propertyRepository.update(propertyId, regionId, resolvedRequest);
    propertyRepository.replaceImages(propertyId, resolvedRequest.images());
    propertyRepository.replacePetPolicy(propertyId, resolvedRequest.petPolicy());
    propertyRepository.replaceOptions(propertyId, resolvedRequest.options());
    petFitScoreService.recalculate(propertyId);
  }

  @Transactional
  public void delete(long agentUserId, long propertyId) {
    if (propertyRepository.findManagedById(propertyId, agentUserId).isEmpty()) {
      throw new IllegalArgumentException("삭제할 매물을 찾을 수 없습니다.");
    }
    propertyRepository.softDelete(propertyId);
  }

  @Transactional
  public void updateAdminStatus(
      long propertyId, AdminProperty.StatusUpdateRequest statusUpdateRequest) {
    if (statusUpdateRequest == null) {
      throw new IllegalArgumentException("변경할 상태를 입력해주세요.");
    }
    String status = normalizeRequiredStatus(statusUpdateRequest.status());
    String rejectionReason =
        StringUtils.hasText(statusUpdateRequest.rejectionReason())
            ? statusUpdateRequest.rejectionReason().trim()
            : null;
    if ("REJECTED".equals(status) && rejectionReason == null) {
      throw new IllegalArgumentException("반려 사유를 입력해주세요.");
    }
    int updated = propertyRepository.updateAdminStatus(propertyId, status, rejectionReason);
    if (updated == 0) {
      throw new IllegalArgumentException("상태를 변경할 매물을 찾을 수 없습니다.");
    }
  }

  @Transactional
  public void forceDelete(long propertyId) {
    int updated = propertyRepository.softDelete(propertyId);
    if (updated == 0) {
      throw new IllegalArgumentException("삭제할 매물을 찾을 수 없습니다.");
    }
  }

  private String normalizeOptionalStatus(String status) {
    if (!StringUtils.hasText(status)) {
      return null;
    }
    return normalizeRequiredStatus(status);
  }

  private String normalizeRequiredStatus(String status) {
    String normalized = StringUtils.hasText(status) ? status.trim().toUpperCase() : "";
    if (!PROPERTY_STATUSES.contains(normalized)) {
      throw new IllegalArgumentException("지원하지 않는 매물 상태입니다.");
    }
    return normalized;
  }

  /**
   * 교차 필드·중첩 선택값만 검증한다. 단일 필드 형식·필수·범위(제목/면적/층/금액 상한 등)는 {@link PropertyForm.Request} 의 Bean
   * Validation(@Valid)이 HTTP 경계에서 처리한다.
   */
  private void validateRequest(PropertyForm.Request request) {
    if (request == null) {
      throw new IllegalArgumentException("매물 정보를 입력해주세요.");
    }
    if (request.region() == null
        || !StringUtils.hasText(request.region().sidoName())
        || !StringUtils.hasText(request.region().sigunguName())
        || !StringUtils.hasText(request.region().dongName())) {
      throw new IllegalArgumentException("시/도, 시/군/구, 읍/면/동을 모두 선택해주세요.");
    }
    validateTradeAmounts(request);
    validatePetPolicy(request.petPolicy());
    validateImages(request.images());
    if (request.floor() != null
        && request.totalFloors() != null
        && request.floor() > request.totalFloors()) {
      throw new IllegalArgumentException("현재 층은 총 층수보다 클 수 없습니다.");
    }
  }

  private void validateImages(List<PropertyForm.ImageInput> images) {
    if (images == null) {
      return;
    }
    if (images.size() > org.example.petjari.util.ValidationRules.PROPERTY_IMAGE_MAX) {
      throw new IllegalArgumentException("매물 사진은 최대 5장까지 등록할 수 있습니다.");
    }
    for (PropertyForm.ImageInput image : images) {
      if (image == null || !StringUtils.hasText(image.imageUrl())) {
        throw new IllegalArgumentException("매물 사진 URL을 입력해주세요.");
      }
      String imageUrl = image.imageUrl().trim();
      if (imageUrl.length() > org.example.petjari.util.ValidationRules.IMAGE_URL_MAX) {
        throw new IllegalArgumentException("매물 사진 URL은 2048자 이내여야 합니다.");
      }
      imageUrlPolicy.validate(imageUrl);
      String imageType = StringUtils.hasText(image.imageType()) ? image.imageType().trim() : "";
      if (!IMAGE_TYPES.contains(imageType)) {
        throw new IllegalArgumentException("매물 사진 유형은 GENERAL만 지원합니다.");
      }
      if (image.sortOrder() != null
          && (image.sortOrder() < 0
              || image.sortOrder()
                  >= org.example.petjari.util.ValidationRules.PROPERTY_IMAGE_MAX)) {
        throw new IllegalArgumentException("사진 정렬 순서는 0 이상 4 이하여야 합니다.");
      }
    }
  }

  private void validatePetPolicy(PropertyForm.PetPolicyInput policy) {
    if (policy == null || policy.petAllowed() == null || !policy.petAllowed()) {
      return;
    }
    if (policy.allowedPetTypes() == null || policy.allowedPetTypes().isEmpty()) {
      throw new IllegalArgumentException("허용할 반려동물 종류를 하나 이상 선택해주세요.");
    }
    if (policy.allowedPetTypes().size() > 3) {
      throw new IllegalArgumentException("허용 반려동물 종류는 최대 3개까지 선택해주세요.");
    }
    if (policy.allowedPetTypes().stream().anyMatch(type -> !PET_TYPES.contains(type))) {
      throw new IllegalArgumentException("지원하지 않는 반려동물 종류가 포함되어 있습니다.");
    }
    if (policy.maxPetSize() == null || !PET_SIZES.contains(policy.maxPetSize())) {
      throw new IllegalArgumentException("허용할 반려동물 크기를 선택해주세요.");
    }
    if (policy.maxPetCount() == null || policy.maxPetCount() < 1 || policy.maxPetCount() > 20) {
      throw new IllegalArgumentException("허용 마릿수는 1마리 이상 20마리 이하로 입력해주세요.");
    }
    if (policy.extraDeposit() != null && policy.extraDeposit() < 0) {
      throw new IllegalArgumentException("반려동물 추가 보증금은 0원 이상이어야 합니다.");
    }
  }

  /** 거래 유형별로 어떤 금액이 필수인지(교차 필드)만 본다. 0 이상·상한 같은 범위는 어노테이션이 본다. */
  private void validateTradeAmounts(PropertyForm.Request request) {
    switch (request.tradeType() == null ? "" : request.tradeType()) {
      case "SALE" -> requireAmount(request.saleAmount(), "매매가");
      case "JEONSE" -> requireAmount(request.depositAmount(), "전세 보증금");
      case "MONTHLY_RENT" -> {
        requireAmount(request.depositAmount(), "보증금");
        requireAmount(request.monthlyRent(), "월세");
      }
      default -> throw new IllegalArgumentException("지원하지 않는 거래 유형입니다.");
    }
  }

  private void requireAmount(Long amount, String label) {
    if (amount == null) {
      throw new IllegalArgumentException(label + "을(를) 입력해주세요.");
    }
  }

  private PropertyForm.Request sanitize(PropertyForm.Request request) {
    Long depositAmount = request.depositAmount();
    Long monthlyRent = request.monthlyRent();
    Long saleAmount = request.saleAmount();

    if ("SALE".equals(request.tradeType())) {
      depositAmount = null;
      monthlyRent = null;
    } else if ("JEONSE".equals(request.tradeType())) {
      monthlyRent = null;
      saleAmount = null;
    } else if ("MONTHLY_RENT".equals(request.tradeType())) {
      saleAmount = null;
    }

    return new PropertyForm.Request(
        request.region(),
        request.title(),
        request.description(),
        request.propertyType(),
        request.tradeType(),
        request.sold(),
        request.address(),
        request.addressDetail(),
        request.latitude(),
        request.longitude(),
        depositAmount,
        monthlyRent,
        saleAmount,
        request.maintenanceFee(),
        request.areaM2(),
        request.floor(),
        request.totalFloors(),
        request.roomCount(),
        request.bathroomCount(),
        request.availableFrom(),
        sanitizeImages(request.images()),
        sanitizePetPolicy(request.petPolicy()),
        request.options());
  }

  private List<PropertyForm.ImageInput> sanitizeImages(List<PropertyForm.ImageInput> images) {
    if (images == null || images.isEmpty()) {
      return List.of();
    }
    java.util.ArrayList<PropertyForm.ImageInput> sanitized = new java.util.ArrayList<>();
    for (int index = 0; index < images.size(); index++) {
      PropertyForm.ImageInput image = images.get(index);
      sanitized.add(
          new PropertyForm.ImageInput(
              image.imageUrl().trim(), image.imageType().trim(), index, image.distorted()));
    }
    return List.copyOf(sanitized);
  }

  private PropertyForm.PetPolicyInput sanitizePetPolicy(PropertyForm.PetPolicyInput policy) {
    if (policy == null || !Boolean.FALSE.equals(policy.petAllowed())) {
      return policy;
    }
    return new PropertyForm.PetPolicyInput(
        false,
        List.of(),
        null,
        0,
        0L,
        policy.hasElevator(),
        policy.hasSafetyGate(),
        policy.hasNonSlipFloor(),
        policy.hasBalconySafety(),
        policy.hasPetWashStation(),
        policy.hasSoundproofing(),
        policy.note());
  }

  private PropertyForm.Request resolveCoordinates(PropertyForm.Request request) {
    if (request.latitude() != null && request.longitude() != null) {
      return request;
    }

    AddressGeocodingService.Coordinates coordinates =
        addressGeocodingService
            .findCoordinates(request.address())
            .orElseThrow(
                () ->
                    new IllegalArgumentException(
                        "주소를 좌표로 변환하지 못했습니다. 주소를 더 정확히 입력하거나 위도와 경도를 직접 입력해주세요."));

    return new PropertyForm.Request(
        request.region(),
        request.title(),
        request.description(),
        request.propertyType(),
        request.tradeType(),
        request.sold(),
        request.address(),
        request.addressDetail(),
        coordinates.latitude(),
        coordinates.longitude(),
        request.depositAmount(),
        request.monthlyRent(),
        request.saleAmount(),
        request.maintenanceFee(),
        request.areaM2(),
        request.floor(),
        request.totalFloors(),
        request.roomCount(),
        request.bathroomCount(),
        request.availableFrom(),
        request.images(),
        request.petPolicy(),
        request.options());
  }

  private ManagedProperty.Detail enrichRegionCodes(ManagedProperty.Detail detail) {
    PropertyForm.RegionSelection region = detail.region();
    String sidoCode = null;
    String sigunguCode = null;
    String dongCode = region.dongCode();

    for (Region sido : regionRepository.findSidoList()) {
      if (!region.sidoName().equals(sido.getName())) {
        continue;
      }
      sidoCode = sido.getCode();
      for (Region sigungu : regionRepository.findSigunguBySido(sidoCode)) {
        if (!region.sigunguName().equals(sigungu.getName())) {
          continue;
        }
        sigunguCode = sigungu.getCode();
        if (StringUtils.hasText(dongCode)) {
          break;
        }
        for (Region dong : regionRepository.findEmdBySigungu(sigunguCode)) {
          if (region.dongName().equals(dong.getName())) {
            dongCode = dong.getCode();
            break;
          }
        }
        break;
      }
      break;
    }

    PropertyForm.RegionSelection enriched =
        new PropertyForm.RegionSelection(
            sidoCode,
            region.sidoName(),
            sigunguCode,
            region.sigunguName(),
            dongCode,
            region.dongName());

    return new ManagedProperty.Detail(
        detail.id(),
        enriched,
        detail.title(),
        detail.description(),
        detail.propertyType(),
        detail.tradeType(),
        detail.listingType(),
        detail.status(),
        detail.sold(),
        detail.address(),
        detail.addressDetail(),
        detail.latitude(),
        detail.longitude(),
        detail.depositAmount(),
        detail.monthlyRent(),
        detail.saleAmount(),
        detail.maintenanceFee(),
        detail.areaM2(),
        detail.floor(),
        detail.totalFloors(),
        detail.roomCount(),
        detail.bathroomCount(),
        detail.availableFrom(),
        detail.rejectionReason(),
        detail.images(),
        detail.petPolicy(),
        detail.options());
  }
}
