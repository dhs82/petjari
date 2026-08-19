package org.example.petjari.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.example.petjari.util.ValidationRules;

public final class PropertyForm {

  private PropertyForm() {}

  /**
   * 매물 등록/수정 폼. 필드 단위 제약은 아래 Bean Validation 어노테이션이 본다. 교차 필드 규칙(거래 유형별 필수 금액, 현재 층 ≤ 총 층수)과 지역
   * 선택값은 어노테이션으로 표현하기 어려워 {@code PropertyService} 에 남는다.
   */
  public record Request(
      RegionSelection region,
      @NotBlank(message = "매물명을 입력해주세요.")
          @Size(max = ValidationRules.TITLE_MAX, message = "매물명은 200자 이내로 입력해주세요.")
          String title,
      @Size(max = ValidationRules.DESCRIPTION_MAX, message = "상세 설명은 2000자 이내로 입력해주세요.")
          String description,
      @NotBlank(message = "매물 종류를 선택해주세요.")
          @Pattern(regexp = ValidationRules.PROPERTY_TYPE, message = "지원하지 않는 매물 종류입니다.")
          String propertyType,
      @NotBlank(message = "거래 유형을 선택해주세요.")
          @Pattern(regexp = ValidationRules.TRADE_TYPE, message = "지원하지 않는 거래 유형입니다.")
          String tradeType,
      Boolean sold,
      @NotBlank(message = "주소를 입력해주세요.") String address,
      String addressDetail,
      Double latitude,
      Double longitude,
      @PositiveOrZero(message = "보증금을 0원 이상으로 입력해주세요.")
          @Max(value = ValidationRules.AMOUNT_MAX, message = "보증금 입력값이 너무 큽니다.")
          Long depositAmount,
      @PositiveOrZero(message = "월세를 0원 이상으로 입력해주세요.")
          @Max(value = ValidationRules.AMOUNT_MAX, message = "월세 입력값이 너무 큽니다.")
          Long monthlyRent,
      @PositiveOrZero(message = "매매가를 0원 이상으로 입력해주세요.")
          @Max(value = ValidationRules.AMOUNT_MAX, message = "매매가 입력값이 너무 큽니다.")
          Long saleAmount,
      @PositiveOrZero(message = "관리비를 0원 이상으로 입력해주세요.")
          @Max(value = ValidationRules.AMOUNT_MAX, message = "관리비 입력값이 너무 큽니다.")
          Long maintenanceFee,
      @NotNull(message = "면적(㎡)을 입력해주세요.")
          @DecimalMin(value = "0", inclusive = false, message = "면적은 0㎡보다 커야 합니다.")
          @DecimalMax(value = ValidationRules.AREA_MAX, message = "면적은 100,000㎡ 이하로 입력해주세요.")
          Double areaM2,
      @Min(value = ValidationRules.FLOOR_MIN, message = "층수를 올바르게 입력해주세요.")
          @Max(value = ValidationRules.FLOOR_MAX, message = "층수를 올바르게 입력해주세요.")
          Integer floor,
      @Min(value = 1, message = "총 층수를 올바르게 입력해주세요.")
          @Max(value = ValidationRules.FLOOR_MAX, message = "총 층수를 올바르게 입력해주세요.")
          Integer totalFloors,
      @Min(value = 0, message = "방 개수를 올바르게 입력해주세요.")
          @Max(value = ValidationRules.ROOM_MAX, message = "방 개수를 올바르게 입력해주세요.")
          Integer roomCount,
      @Min(value = 0, message = "욕실 개수를 올바르게 입력해주세요.")
          @Max(value = ValidationRules.ROOM_MAX, message = "욕실 개수를 올바르게 입력해주세요.")
          Integer bathroomCount,
      String availableFrom,
      @Size(max = ValidationRules.PROPERTY_IMAGE_MAX, message = "매물 사진은 최대 5장까지 등록할 수 있습니다.")
          List<@Valid ImageInput> images,
      @Valid PetPolicyInput petPolicy,
      List<OptionInput> options) {

    /** 하위호환: options 없이 호출하던 기존 코드/테스트용. options 는 빈 리스트로 채운다. */
    public Request(
        RegionSelection region,
        String title,
        String description,
        String propertyType,
        String tradeType,
        Boolean sold,
        String address,
        String addressDetail,
        Double latitude,
        Double longitude,
        Long depositAmount,
        Long monthlyRent,
        Long saleAmount,
        Long maintenanceFee,
        Double areaM2,
        Integer floor,
        Integer totalFloors,
        Integer roomCount,
        Integer bathroomCount,
        String availableFrom,
        List<ImageInput> images,
        PetPolicyInput petPolicy) {
      this(
          region,
          title,
          description,
          propertyType,
          tradeType,
          sold,
          address,
          addressDetail,
          latitude,
          longitude,
          depositAmount,
          monthlyRent,
          saleAmount,
          maintenanceFee,
          areaM2,
          floor,
          totalFloors,
          roomCount,
          bathroomCount,
          availableFrom,
          images,
          petPolicy,
          List.of());
    }
  }

  public record RegionSelection(
      String sidoCode,
      String sidoName,
      String sigunguCode,
      String sigunguName,
      String dongCode,
      String dongName) {}

  /** 매물 사진 입력. {@code distorted} 는 비율 왜곡(가로 늘림) 감지 결과(TRUE=왜곡, FALSE=정상, null=미검사). */
  public record ImageInput(
      @NotBlank(message = "매물 사진 URL을 입력해주세요.")
          @Size(max = ValidationRules.IMAGE_URL_MAX, message = "매물 사진 URL은 2048자 이내여야 합니다.")
          String imageUrl,
      @NotBlank(message = "매물 사진 유형을 입력해주세요.")
          @Pattern(regexp = "^GENERAL$", message = "매물 사진 유형은 GENERAL만 지원합니다.")
          String imageType,
      @Min(value = 0, message = "사진 정렬 순서는 0 이상이어야 합니다.")
          @Max(value = ValidationRules.PROPERTY_IMAGE_MAX - 1, message = "사진 정렬 순서는 4 이하여야 합니다.")
          Integer sortOrder,
      Boolean distorted) {

    /** 하위호환: distorted 없이 호출하던 기존 코드/테스트용. 미검사(null)로 채운다. */
    public ImageInput(String imageUrl, String imageType, Integer sortOrder) {
      this(imageUrl, imageType, sortOrder, null);
    }
  }

  /**
   * 반려동물 동반 입주 정책과 실제 생활 안전 설비. 허용 동물은 DOG,CAT,OTHER 코드 목록이며, {@code maxPetSize}는
   * SMALL,MEDIUM,LARGE,ANY 중 하나를 사용한다.
   */
  public record PetPolicyInput(
      Boolean petAllowed,
      @Size(max = 3, message = "허용 반려동물 종류는 최대 3개까지 선택해주세요.")
          List<
                  @Pattern(
                      regexp = "^(DOG|CAT|OTHER)$",
                      message = "반려동물 종류는 DOG, CAT, OTHER 중 하나여야 합니다.")
                  String>
              allowedPetTypes,
      @Pattern(
              regexp = "^(SMALL|MEDIUM|LARGE|ANY)$",
              message = "반려동물 크기는 SMALL, MEDIUM, LARGE, ANY 중 하나여야 합니다.")
          String maxPetSize,
      @Min(value = 0, message = "허용 마릿수는 0 이상이어야 합니다.")
          @Max(value = 20, message = "허용 마릿수는 20 이하로 입력해주세요.")
          Integer maxPetCount,
      @PositiveOrZero(message = "반려동물 추가 보증금은 0원 이상이어야 합니다.")
          @Max(value = ValidationRules.AMOUNT_MAX, message = "반려동물 추가 보증금 입력값이 너무 큽니다.")
          Long extraDeposit,
      Boolean hasElevator,
      Boolean hasSafetyGate,
      Boolean hasNonSlipFloor,
      Boolean hasBalconySafety,
      Boolean hasPetWashStation,
      Boolean hasSoundproofing,
      @Size(max = 500, message = "반려동물 정책 안내는 500자 이내로 입력해주세요.") String note) {}

  /**
   * 매물 옵션 입력. {@code optionType} 은 {@link PropertyOption} 코드, {@code source} 는
   * AI_DETECTED|USER_MANUAL, {@code confidence} 는 AI 인식 신뢰도(0~1, 수동이면 null).
   */
  public record OptionInput(String optionType, String source, Double confidence) {}
}
