package org.example.petjari.model;

/** 사용자별 펫 적합도 카테고리 가중치. 합이 100일 필요 없고 점수 계산 시 정규화한다. */
public record PetFitWeights(
    int access,
    int petMobilitySafety,
    int veterinary,
    int walkingParks,
    int dailyConvenience,
    int petServices,
    int transit) {

  /** 비로그인/미설정 사용자 기본값. 반려동물 안전과 동물병원 접근에 가장 큰 비중을 둔다. */
  public static final PetFitWeights DEFAULT = new PetFitWeights(15, 20, 20, 15, 10, 10, 10);

  public PetFitWeights {
    access = clamp(access);
    petMobilitySafety = clamp(petMobilitySafety);
    veterinary = clamp(veterinary);
    walkingParks = clamp(walkingParks);
    dailyConvenience = clamp(dailyConvenience);
    petServices = clamp(petServices);
    transit = clamp(transit);
  }

  private static int clamp(int value) {
    return Math.max(0, Math.min(100, value));
  }
}
