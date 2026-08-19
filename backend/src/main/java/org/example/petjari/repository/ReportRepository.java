package org.example.petjari.repository;

import java.util.List;
import java.util.Map;
import org.example.petjari.mapper.ReportMapper;
import org.example.petjari.model.AdminReport;
import org.example.petjari.model.CommunityReport;
import org.example.petjari.repository.support.RowMap;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

@Repository
public class ReportRepository {

  private final ReportMapper reportMapper;

  public ReportRepository(ReportMapper reportMapper) {
    this.reportMapper = reportMapper;
  }

  public long countByReporterAndProperty(long reporterUserId, long propertyId) {
    Long count = reportMapper.countByReporterAndProperty(reporterUserId, propertyId);
    return count == null ? 0 : count;
  }

  public List<AdminReport.Summary> findAdminReports(String status) {
    String normalizedStatus = null;
    if (StringUtils.hasText(status)) {
      normalizedStatus = status.trim().toUpperCase();
    }
    return reportMapper.findAdminReports(normalizedStatus).stream()
        .map(this::mapAdminReport)
        .toList();
  }

  public List<CommunityReport> findCommunityReports() {
    return reportMapper.findCommunityReports().stream().map(this::mapCommunityReport).toList();
  }

  public void addPropertyReport(
      long reporterUserId, long propertyId, String reportType, String reason) {
    reportMapper.addPropertyReport(reporterUserId, propertyId, reportType, reason);
  }

  public int updateAdminStatus(
      long reportId, long adminUserId, String status, String resultMessage) {
    return reportMapper.updateAdminStatus(reportId, adminUserId, status, trimToNull(resultMessage));
  }

  private AdminReport.Summary mapAdminReport(Map<String, Object> row) {
    return new AdminReport.Summary(
        RowMap.longValue(row, "id"),
        RowMap.string(row, "report_type"),
        RowMap.string(row, "status"),
        RowMap.string(row, "reason"),
        RowMap.longObject(row, "property_id"),
        RowMap.string(row, "property_title"),
        RowMap.longObject(row, "review_id"),
        RowMap.string(row, "review_excerpt"),
        RowMap.string(row, "reporter_name"),
        RowMap.string(row, "reporter_email"),
        RowMap.string(row, "handled_by_name"),
        RowMap.string(row, "result_message"),
        RowMap.timestampString(row, "created_at"),
        RowMap.timestampString(row, "handled_at"));
  }

  private CommunityReport mapCommunityReport(Map<String, Object> row) {
    return new CommunityReport(
        RowMap.longValue(row, "id"),
        RowMap.string(row, "report_type"),
        RowMap.string(row, "status"),
        RowMap.string(row, "reason"),
        RowMap.longObject(row, "property_id"),
        RowMap.string(row, "property_title"),
        RowMap.longObject(row, "review_id"),
        RowMap.string(row, "review_excerpt"),
        RowMap.string(row, "reporter_name"),
        RowMap.string(row, "result_message"),
        RowMap.timestampString(row, "created_at"),
        RowMap.timestampString(row, "handled_at"));
  }

  private static String trimToNull(String value) {
    return StringUtils.hasText(value) ? value.trim() : null;
  }
}
