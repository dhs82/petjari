package org.example.petjari.repository;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.example.petjari.mapper.AdminStatisticsMapper;
import org.example.petjari.model.AdminStatistics;
import org.example.petjari.repository.support.RowMap;
import org.springframework.stereotype.Repository;

@Repository
public class AdminStatisticsRepository {

  private static final List<BucketDefinition> SCORE_BUCKETS =
      List.of(
          new BucketDefinition("0_39", "0-39점"),
          new BucketDefinition("40_59", "40-59점"),
          new BucketDefinition("60_79", "60-79점"),
          new BucketDefinition("80_100", "80점 이상"));

  private final AdminStatisticsMapper mapper;

  public AdminStatisticsRepository(AdminStatisticsMapper mapper) {
    this.mapper = mapper;
  }

  public AdminStatistics.Dashboard findDashboard() {
    AdminStatistics.Kpis kpis = findKpis();
    long totalUsers = kpis.totalUsers();
    long totalProperties = kpis.totalProperties();
    long totalReports = kpis.totalReports();
    long totalOffers = kpis.totalOffers();

    return new AdminStatistics.Dashboard(
        LocalDateTime.now().toString(),
        kpis,
        breakdown(
            mapper.findUserRoleBreakdown(),
            totalUsers,
            Map.of("USER", "일반회원", "AGENT", "중개사", "ADMIN", "관리자")),
        breakdown(
            mapper.findUserStatusBreakdown(),
            totalUsers,
            Map.of("ACTIVE", "활성", "SUSPENDED", "정지", "WITHDRAWN", "탈퇴")),
        breakdown(
            mapper.findPropertyStatusBreakdown(),
            totalProperties,
            Map.of("PENDING", "상태 보류", "ACTIVE", "게시 중", "REJECTED", "반려")),
        breakdown(
            mapper.findPropertyTypeBreakdown(),
            totalProperties,
            Map.of(
                "APARTMENT",
                "아파트",
                "OFFICETEL",
                "오피스텔",
                "VILLA",
                "빌라",
                "HOUSE",
                "주택",
                "ROOM",
                "원룸",
                "OTHER",
                "기타")),
        breakdown(
            mapper.findTradeTypeBreakdown(),
            totalProperties,
            Map.of("MONTHLY_RENT", "월세", "JEONSE", "전세", "SALE", "매매")),
        breakdown(
            mapper.findReportStatusBreakdown(),
            totalReports,
            Map.of("RECEIVED", "접수", "REVIEWING", "검토 중", "RESOLVED", "처리 완료", "REJECTED", "기각")),
        breakdown(mapper.findReportTypeBreakdown(), totalReports, Map.of()),
        breakdown(
            mapper.findOfferStatusBreakdown(),
            totalOffers,
            Map.of("PENDING", "대기", "SELECTED", "선택", "REJECTED", "거절", "CLOSED", "마감")),
        findPetFitScoreDistribution(kpis.scoredProperties()),
        findPetPolicyCoverage(totalProperties),
        findActivityTrend(),
        findTopRegions(),
        findTopAgents(),
        findQueueMetrics(kpis));
  }

  private AdminStatistics.Kpis findKpis() {
    Map<String, Object> row = mapper.findKpiCounts();
    long totalUsers = RowMap.longValue(row, "total_users");
    long totalProperties = RowMap.longValue(row, "total_properties");
    long totalReports = RowMap.longValue(row, "total_reports");
    long totalOffers = RowMap.longValue(row, "total_offers");
    long scoredProperties = RowMap.longValue(row, "scored_properties");
    long resolvedReports = RowMap.longValue(row, "resolved_reports");
    long selectedOffers = RowMap.longValue(row, "selected_offers");
    Double averagePetFitScore = RowMap.doubleObject(row, "average_pet_fit_score");

    return new AdminStatistics.Kpis(
        totalUsers,
        RowMap.longValue(row, "active_users"),
        RowMap.longValue(row, "agent_users"),
        RowMap.longValue(row, "admin_users"),
        totalProperties,
        RowMap.longValue(row, "active_properties"),
        RowMap.longValue(row, "pending_properties"),
        RowMap.longValue(row, "rejected_properties"),
        RowMap.longValue(row, "sold_properties"),
        RowMap.longValue(row, "open_reports"),
        resolvedReports,
        totalReports,
        RowMap.longValue(row, "total_reviews"),
        totalOffers,
        selectedOffers,
        scoredProperties,
        round(averagePetFitScore == null ? 0 : averagePetFitScore),
        ratio(scoredProperties, totalProperties),
        ratio(resolvedReports, totalReports),
        ratio(selectedOffers, totalOffers));
  }

  private List<AdminStatistics.Breakdown> breakdown(
      List<Map<String, Object>> rows, long total, Map<String, String> labels) {
    return rows.stream()
        .map(
            row -> {
              String key = RowMap.string(row, "item_key");
              long count = RowMap.longValue(row, "count");
              return new AdminStatistics.Breakdown(
                  key,
                  labels.getOrDefault(key, RowMap.string(row, "item_label")),
                  count,
                  ratio(count, total));
            })
        .toList();
  }

  private List<AdminStatistics.ScoreBucket> findPetFitScoreDistribution(long total) {
    Map<String, Long> counts = new LinkedHashMap<>();
    SCORE_BUCKETS.forEach(bucket -> counts.put(bucket.key(), 0L));
    mapper
        .findPetFitScoreDistribution()
        .forEach(row -> counts.put(RowMap.string(row, "item_key"), RowMap.longValue(row, "count")));

    return SCORE_BUCKETS.stream()
        .map(
            bucket ->
                new AdminStatistics.ScoreBucket(
                    bucket.key(),
                    bucket.label(),
                    counts.get(bucket.key()),
                    ratio(counts.get(bucket.key()), total)))
        .toList();
  }

  private List<AdminStatistics.Coverage> findPetPolicyCoverage(long totalProperties) {
    Map<String, Object> row = mapper.findPetPolicyCoverage();
    return List.of(
        coverage("policy", "반려동물 정책", RowMap.longValue(row, "policy"), totalProperties),
        coverage("scored", "펫 적합도 점수", RowMap.longValue(row, "scored"), totalProperties),
        coverage("geocoded", "지도 좌표", RowMap.longValue(row, "geocoded"), totalProperties),
        coverage("imaged", "대표 이미지", RowMap.longValue(row, "imaged"), totalProperties));
  }

  private List<AdminStatistics.ActivityPoint> findActivityTrend() {
    LocalDate start = LocalDate.now().minusDays(13);
    Date startDate = Date.valueOf(start);
    Map<LocalDate, Long> users = dailyCounts(mapper.findDailyUsers(startDate));
    Map<LocalDate, Long> properties = dailyCounts(mapper.findDailyProperties(startDate));
    Map<LocalDate, Long> reports = dailyCounts(mapper.findDailyReports(startDate));
    Map<LocalDate, Long> reviews = dailyCounts(mapper.findDailyReviews(startDate));
    Map<LocalDate, Long> offers = dailyCounts(mapper.findDailyOffers(startDate));

    return start
        .datesUntil(LocalDate.now().plusDays(1))
        .map(
            date ->
                new AdminStatistics.ActivityPoint(
                    date.toString(),
                    users.getOrDefault(date, 0L),
                    properties.getOrDefault(date, 0L),
                    reports.getOrDefault(date, 0L),
                    reviews.getOrDefault(date, 0L),
                    offers.getOrDefault(date, 0L)))
        .toList();
  }

  private Map<LocalDate, Long> dailyCounts(List<Map<String, Object>> rows) {
    Map<LocalDate, Long> result = new LinkedHashMap<>();
    rows.forEach(
        row ->
            result.put(
                toLocalDate(RowMap.object(row, "stat_day")), RowMap.longValue(row, "count")));
    return result;
  }

  private List<AdminStatistics.RegionRank> findTopRegions() {
    return mapper.findTopRegions().stream()
        .map(
            row ->
                new AdminStatistics.RegionRank(
                    RowMap.string(row, "region_name"),
                    RowMap.longValue(row, "property_count"),
                    RowMap.longValue(row, "active_count"),
                    round(RowMap.doubleObject(row, "average_score"))))
        .toList();
  }

  private List<AdminStatistics.AgentRank> findTopAgents() {
    return mapper.findTopAgents().stream()
        .map(
            row ->
                new AdminStatistics.AgentRank(
                    RowMap.string(row, "agent_name"),
                    RowMap.string(row, "agent_email"),
                    RowMap.longValue(row, "total_properties"),
                    RowMap.longValue(row, "active_properties"),
                    RowMap.longValue(row, "pending_properties"),
                    RowMap.longValue(row, "rejected_properties")))
        .toList();
  }

  private List<AdminStatistics.QueueMetric> findQueueMetrics(AdminStatistics.Kpis kpis) {
    double reportAverageAge = averageOpenReportAge();
    long ownerListings = RowMap.longValue(mapper.findKpiCounts(), "owner_listings");
    return List.of(
        new AdminStatistics.QueueMetric(
            "pendingProperties", "상태 보류 매물", kpis.pendingProperties(), 0, "건"),
        new AdminStatistics.QueueMetric(
            "openReports", "미처리 신고", kpis.openReports(), reportAverageAge, "일 평균 경과"),
        new AdminStatistics.QueueMetric("ownerListings", "제안 수신 중인 집주인 매물", ownerListings, 0, "건"),
        new AdminStatistics.QueueMetric(
            "rejectedProperties", "반려 매물", kpis.rejectedProperties(), 0, "건"));
  }

  private AdminStatistics.Coverage coverage(String key, String label, long count, long total) {
    return new AdminStatistics.Coverage(key, label, count, total, ratio(count, total));
  }

  private double averageOpenReportAge() {
    List<LocalDateTime> createdAts =
        mapper.findOpenReportCreatedAts().stream()
            .map(row -> toLocalDateTime(RowMap.object(row, "created_at")))
            .toList();
    if (createdAts.isEmpty()) {
      return 0;
    }

    LocalDateTime now = LocalDateTime.now();
    double totalDays =
        createdAts.stream()
            .mapToLong(createdAt -> Math.max(0, ChronoUnit.DAYS.between(createdAt, now)))
            .sum();
    return round(totalDays / createdAts.size());
  }

  private double ratio(long count, long total) {
    return total <= 0 ? 0 : round(count * 100.0 / total);
  }

  private double round(Double value) {
    return value == null ? 0 : round(value.doubleValue());
  }

  private double round(double value) {
    return Math.round(value * 10.0) / 10.0;
  }

  private LocalDate toLocalDate(Object value) {
    if (value instanceof LocalDate date) {
      return date;
    }
    if (value instanceof Date date) {
      return date.toLocalDate();
    }
    if (value instanceof Timestamp timestamp) {
      return timestamp.toLocalDateTime().toLocalDate();
    }
    if (value instanceof java.util.Date date) {
      return new Date(date.getTime()).toLocalDate();
    }
    return LocalDate.parse(String.valueOf(value));
  }

  private LocalDateTime toLocalDateTime(Object value) {
    if (value instanceof LocalDateTime dateTime) {
      return dateTime;
    }
    if (value instanceof Timestamp timestamp) {
      return timestamp.toLocalDateTime();
    }
    return LocalDateTime.parse(String.valueOf(value).replace(' ', 'T'));
  }

  private record BucketDefinition(String key, String label) {}
}
