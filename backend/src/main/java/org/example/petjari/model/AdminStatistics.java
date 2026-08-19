package org.example.petjari.model;

import java.util.List;

public final class AdminStatistics {

  private AdminStatistics() {}

  public record Dashboard(
      String generatedAt,
      Kpis kpis,
      List<Breakdown> userRoles,
      List<Breakdown> userStatuses,
      List<Breakdown> propertyStatuses,
      List<Breakdown> propertyTypes,
      List<Breakdown> tradeTypes,
      List<Breakdown> reportStatuses,
      List<Breakdown> reportTypes,
      List<Breakdown> offerStatuses,
      List<ScoreBucket> petFitScoreDistribution,
      List<Coverage> petFitCoverage,
      List<ActivityPoint> activityTrend,
      List<RegionRank> topRegions,
      List<AgentRank> topAgents,
      List<QueueMetric> queueMetrics) {}

  public record Kpis(
      long totalUsers,
      long activeUsers,
      long agentUsers,
      long adminUsers,
      long totalProperties,
      long activeProperties,
      long pendingProperties,
      long rejectedProperties,
      long soldProperties,
      long openReports,
      long resolvedReports,
      long totalReports,
      long totalReviews,
      long totalOffers,
      long selectedOffers,
      long scoredProperties,
      double averagePetFitScore,
      double petFitCoverageRate,
      double reportResolutionRate,
      double offerSelectionRate) {}

  public record Breakdown(String key, String label, long count, double ratio) {}

  public record ScoreBucket(String key, String label, long count, double ratio) {}

  public record Coverage(String key, String label, long available, long total, double ratio) {}

  public record ActivityPoint(
      String date, long users, long properties, long reports, long reviews, long offers) {}

  public record RegionRank(
      String regionName, long propertyCount, long activeCount, double averagePetFitScore) {}

  public record AgentRank(
      String agentName,
      String agentEmail,
      long totalProperties,
      long activeProperties,
      long pendingProperties,
      long rejectedProperties) {}

  public record QueueMetric(String key, String label, long count, double value, String unit) {}
}
