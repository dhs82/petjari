package org.example.petjari.model;

import java.util.List;

public final class ManagedProperty {

  private ManagedProperty() {}

  public record Summary(
      long id,
      String title,
      String propertyType,
      String tradeType,
      String listingType,
      String status,
      boolean sold,
      String address,
      Long depositAmount,
      Long monthlyRent,
      Long saleAmount,
      String thumbnailUrl,
      String rejectionReason,
      String createdAt,
      String updatedAt) {}

  public record Detail(
      long id,
      PropertyForm.RegionSelection region,
      String title,
      String description,
      String propertyType,
      String tradeType,
      String listingType,
      String status,
      boolean sold,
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
      String rejectionReason,
      List<PropertyForm.ImageInput> images,
      PropertyForm.PetPolicyInput petPolicy,
      List<PropertyForm.OptionInput> options) {}
}
