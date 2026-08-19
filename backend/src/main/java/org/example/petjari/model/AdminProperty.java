package org.example.petjari.model;

public final class AdminProperty {

  private AdminProperty() {}

  public record Summary(
      long id,
      String title,
      String propertyType,
      String tradeType,
      String status,
      boolean sold,
      String address,
      String regionName,
      String agentName,
      String agentEmail,
      Long depositAmount,
      Long monthlyRent,
      Long saleAmount,
      String thumbnailUrl,
      String rejectionReason,
      String createdAt,
      String updatedAt) {}

  public record StatusUpdateRequest(String status, String rejectionReason) {}
}
