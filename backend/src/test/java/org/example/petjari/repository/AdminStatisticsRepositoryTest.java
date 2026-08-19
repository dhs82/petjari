package org.example.petjari.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.example.petjari.mapper.AdminStatisticsFixtureMapper;
import org.example.petjari.model.AdminStatistics;
import org.example.petjari.util.EmailIdentityHash;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class AdminStatisticsRepositoryTest {

  @Autowired private AdminStatisticsRepository adminStatisticsRepository;
  @Autowired private AdminStatisticsFixtureMapper fixtureMapper;

  @Test
  @DisplayName("관리자 통계 대시보드에 KPI와 운영 차트 데이터를 집계한다")
  void findsDashboardStatistics() {
    String suffix = String.valueOf(System.nanoTime());
    long adminId = insertUser("stats-admin-" + suffix + "@example.com", "관리자", "ADMIN");
    long agentId = insertUser("stats-agent-" + suffix + "@example.com", "통계 중개사", "AGENT");
    long userId = insertUser("stats-user-" + suffix + "@example.com", "통계 회원", "USER");
    long regionId = insertRegion("통계시" + suffix, "검증구", "대시동");

    long activePropertyId = insertProperty(agentId, regionId, "ACTIVE", "APARTMENT", "SALE", false);
    long pendingPropertyId = insertProperty(agentId, regionId, "PENDING", "VILLA", "JEONSE", true);
    long rejectedPropertyId =
        insertProperty(agentId, regionId, "REJECTED", "ROOM", "MONTHLY_RENT", false);

    insertPetPolicy(activePropertyId);
    insertPetFitScore(activePropertyId, 87.5);
    insertPetFitScore(pendingPropertyId, 64.0);
    insertImage(activePropertyId);
    insertReport(
        userId,
        activePropertyId,
        adminId,
        "FALSE_INFO",
        "RECEIVED",
        LocalDateTime.now().minusDays(3));
    insertReport(
        userId,
        rejectedPropertyId,
        adminId,
        "WRONG_PET_POLICY",
        "RESOLVED",
        LocalDateTime.now().minusDays(1));
    insertReview(activePropertyId, userId);
    insertOffer(pendingPropertyId, agentId, "PENDING");
    insertOffer(rejectedPropertyId, agentId, "SELECTED");

    AdminStatistics.Dashboard dashboard = adminStatisticsRepository.findDashboard();

    assertThat(dashboard.kpis().totalUsers()).isGreaterThanOrEqualTo(3);
    assertThat(dashboard.kpis().totalProperties()).isGreaterThanOrEqualTo(3);
    assertThat(dashboard.kpis().pendingProperties()).isGreaterThanOrEqualTo(1);
    assertThat(dashboard.kpis().rejectedProperties()).isGreaterThanOrEqualTo(1);
    assertThat(dashboard.kpis().totalOffers()).isGreaterThanOrEqualTo(2);
    assertThat(dashboard.kpis().selectedOffers()).isGreaterThanOrEqualTo(1);
    assertThat(dashboard.kpis().averagePetFitScore()).isGreaterThan(0);
    assertThat(dashboard.propertyStatuses())
        .extracting(AdminStatistics.Breakdown::key)
        .contains("ACTIVE", "PENDING", "REJECTED");
    assertThat(dashboard.petFitScoreDistribution())
        .extracting(AdminStatistics.ScoreBucket::key)
        .contains("60_79", "80_100");
    assertThat(dashboard.petFitCoverage())
        .extracting(AdminStatistics.Coverage::key)
        .contains("policy", "scored", "geocoded", "imaged");
    assertThat(dashboard.activityTrend()).hasSize(14);
    assertThat(dashboard.topRegions())
        .extracting(AdminStatistics.RegionRank::regionName)
        .anyMatch(name -> name.contains("통계시" + suffix));
    assertThat(dashboard.topAgents())
        .extracting(AdminStatistics.AgentRank::agentEmail)
        .contains("stats-agent-" + suffix + "@example.com");
    assertThat(dashboard.queueMetrics())
        .extracting(AdminStatistics.QueueMetric::key)
        .contains("pendingProperties", "openReports", "ownerListings", "rejectedProperties");
  }

  private long insertUser(String email, String name, String role) {
    Map<String, Object> params = params("email", email, "name", name, "role", role);
    params.put("identityEmailHash", EmailIdentityHash.sha256(email));
    fixtureMapper.insertUser(params);
    return generatedId(params);
  }

  private long insertRegion(String sido, String sigungu, String eupmyeondong) {
    String code = "S" + Long.toString(System.nanoTime(), 36);
    Map<String, Object> params =
        params("sido", sido, "sigungu", sigungu, "eupmyeondong", eupmyeondong, "code", code);
    fixtureMapper.insertRegion(params);
    return generatedId(params);
  }

  private long insertProperty(
      long agentId,
      long regionId,
      String status,
      String propertyType,
      String tradeType,
      boolean acceptingOffers) {
    Map<String, Object> params =
        params(
            "agentId",
            agentId,
            "regionId",
            regionId,
            "title",
            "통계 매물 " + status + " " + System.nanoTime(),
            "propertyType",
            propertyType,
            "tradeType",
            tradeType,
            "status",
            status,
            "acceptingOffers",
            acceptingOffers);
    fixtureMapper.insertProperty(params);
    return generatedId(params);
  }

  private void insertPetPolicy(long propertyId) {
    fixtureMapper.insertPetPolicy(params("propertyId", propertyId));
  }

  private void insertPetFitScore(long propertyId, double score) {
    fixtureMapper.insertPetFitScore(params("propertyId", propertyId, "score", score));
  }

  private void insertImage(long propertyId) {
    fixtureMapper.insertImage(params("propertyId", propertyId));
  }

  private void insertReport(
      long reporterId,
      long propertyId,
      long adminId,
      String reportType,
      String status,
      LocalDateTime createdAt) {
    fixtureMapper.insertReport(
        params(
            "reporterId",
            reporterId,
            "propertyId",
            propertyId,
            "reportType",
            reportType,
            "status",
            status,
            "adminId",
            adminId,
            "createdAt",
            Timestamp.valueOf(createdAt)));
  }

  private void insertReview(long propertyId, long userId) {
    fixtureMapper.insertReview(params("propertyId", propertyId, "userId", userId));
  }

  private void insertOffer(long propertyId, long agentId, String status) {
    fixtureMapper.insertOffer(
        params("propertyId", propertyId, "agentId", agentId, "status", status));
  }

  private Map<String, Object> params(Object... pairs) {
    Map<String, Object> params = new LinkedHashMap<>();
    for (int i = 0; i < pairs.length; i += 2) {
      params.put((String) pairs[i], pairs[i + 1]);
    }
    return params;
  }

  private long generatedId(Map<String, Object> params) {
    Object id = params.get("id");
    if (id instanceof Number number) {
      return number.longValue();
    }
    throw new IllegalStateException("Generated id missing in fixture mapper");
  }
}
