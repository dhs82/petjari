package org.example.petjari.model;

/**
 * 지도/상세 표시용 매물 항목. {@code petjari} DB의 {@code properties} + {@code regions} 조인 결과를 발췌한다.
 *
 * <p>좌표 JSON 키는 지도 API 관례에 따라 {@code lat/lng} 단축형을 쓴다. {@code sold}는 거래완료 여부(지도 팔림/판매중 필터)이고,
 * {@code status}는 등록 승인 상태로 의미가 다르다.
 */
public record Property(
    long id,
    String title,
    String description,
    String propertyType,
    String tradeType,
    String status,
    boolean sold,
    String address,
    String addressDetail,
    Double lat,
    Double lng,
    Long depositAmount,
    Long monthlyRent,
    Long saleAmount,
    Long maintenanceFee,
    Double areaM2,
    Integer floor,
    Integer totalFloors,
    Integer roomCount,
    Integer bathroomCount,
    String sido,
    String sigungu,
    String eupmyeondong,
    String thumbnailUrl,
    long reviewCount,
    Double petFitScore,
    PropertyForm.PetPolicyInput petPolicy,
    String createdAt) {}
