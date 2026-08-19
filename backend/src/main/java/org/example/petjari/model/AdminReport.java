package org.example.petjari.model;

public final class AdminReport {

  private AdminReport() {}

  public record Summary(
      long id,
      String reportType,
      String status,
      String reason,
      Long propertyId,
      String propertyTitle,
      Long reviewId,
      String reviewExcerpt,
      String reporterName,
      String reporterEmail,
      String handledByName,
      String resultMessage,
      String createdAt,
      String handledAt) {}

  public record StatusUpdateRequest(String status, String resultMessage) {}
}
