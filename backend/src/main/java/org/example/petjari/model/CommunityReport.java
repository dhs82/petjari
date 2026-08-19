package org.example.petjari.model;

public record CommunityReport(
    long id,
    String reportType,
    String status,
    String reason,
    Long propertyId,
    String propertyTitle,
    Long reviewId,
    String reviewExcerpt,
    String reporterName,
    String resultMessage,
    String createdAt,
    String handledAt) {}
