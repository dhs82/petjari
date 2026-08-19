package org.example.petjari.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 가구 단위 반려동물 프로필. 추천 호환성 판정과 개인화 가중치의 근거로 사용한다. */
public final class PetProfile {

  private PetProfile() {}

  public record Response(
      String primaryPetType,
      String petSize,
      int petCount,
      boolean hasMobilityNeeds,
      boolean needsQuietHome,
      boolean needsNearbyVet,
      boolean needsWalkingSpace,
      String note) {

    public static Response empty() {
      return new Response(null, null, 0, false, false, false, false, null);
    }
  }

  public record Request(
      @NotBlank(message = "주 반려동물 종류를 선택해주세요.")
          @Pattern(
              regexp = "^(DOG|CAT|BOTH|OTHER)$",
              message = "반려동물 종류는 DOG, CAT, BOTH, OTHER 중 하나여야 합니다.")
          String primaryPetType,
      @NotBlank(message = "반려동물 크기를 선택해주세요.")
          @Pattern(
              regexp = "^(SMALL|MEDIUM|LARGE|MIXED)$",
              message = "반려동물 크기는 SMALL, MEDIUM, LARGE, MIXED 중 하나여야 합니다.")
          String petSize,
      @Min(value = 1, message = "반려동물 수는 1마리 이상이어야 합니다.")
          @Max(value = 20, message = "반려동물 수는 20마리 이하로 입력해주세요.")
          int petCount,
      boolean hasMobilityNeeds,
      boolean needsQuietHome,
      boolean needsNearbyVet,
      boolean needsWalkingSpace,
      @Size(max = 500, message = "반려동물 프로필 메모는 500자 이내로 입력해주세요.") String note) {}
}
