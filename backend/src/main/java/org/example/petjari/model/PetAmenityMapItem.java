package org.example.petjari.model;

/** 지도 표시용 반려동물 생활 시설. facilityType은 저장된 원천 분류를 그대로 노출한다. */
public record PetAmenityMapItem(
    String name,
    String facilityType,
    String subType,
    Double latitude,
    Double longitude,
    String address,
    String phone) {}
