package org.example.petjari.service;

import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.AdminReport;
import org.example.petjari.model.CommunityReport;
import org.example.petjari.repository.PropertyRepository;
import org.example.petjari.repository.ReportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class ReportService {

  private static final Set<String> PROPERTY_REPORT_TYPES =
      Set.of("FALSE_PROPERTY", "WRONG_PET_POLICY", "FRAUD", "OTHER");
  private static final Set<String> REPORT_STATUSES =
      Set.of("RECEIVED", "REVIEWING", "RESOLVED", "REJECTED");

  private final ReportRepository reportRepository;
  private final PropertyRepository propertyRepository;

  @Transactional(readOnly = true)
  public List<AdminReport.Summary> findAdminReports(String status) {
    return reportRepository.findAdminReports(normalizeOptionalStatus(status));
  }

  @Transactional(readOnly = true)
  public List<CommunityReport> findCommunityReports() {
    return reportRepository.findCommunityReports();
  }

  @Transactional
  public void createPropertyReport(
      long reporterUserId, long propertyId, String reportType, String reason) {
    if (propertyRepository.findById(propertyId).isEmpty()) {
      throw new IllegalArgumentException("신고할 매물을 찾을 수 없습니다.");
    }

    String normalizedType = normalizeReportType(reportType);
    String trimmedReason = StringUtils.hasText(reason) ? reason.trim() : "";
    if (trimmedReason.length() < 5) {
      throw new IllegalArgumentException("신고 사유는 5자 이상 입력해주세요.");
    }
    if (trimmedReason.length() > 1000) {
      throw new IllegalArgumentException("신고 사유는 1000자 이하로 입력해주세요.");
    }
    if (reportRepository.countByReporterAndProperty(reporterUserId, propertyId) > 0) {
      throw new IllegalArgumentException("이미 접수되어 검토 중인 신고가 있습니다.");
    }

    reportRepository.addPropertyReport(reporterUserId, propertyId, normalizedType, trimmedReason);
  }

  @Transactional
  public void updateAdminStatus(
      long adminUserId, long reportId, AdminReport.StatusUpdateRequest request) {
    if (request == null) {
      throw new IllegalArgumentException("변경할 신고 상태를 입력해주세요.");
    }

    int updated =
        reportRepository.updateAdminStatus(
            reportId,
            adminUserId,
            normalizeRequiredStatus(request.status()),
            request.resultMessage());
    if (updated == 0) {
      throw new IllegalArgumentException("처리할 신고를 찾을 수 없습니다.");
    }
  }

  private String normalizeOptionalStatus(String status) {
    if (!StringUtils.hasText(status)) {
      return null;
    }
    return normalizeRequiredStatus(status);
  }

  private String normalizeRequiredStatus(String status) {
    String normalized = StringUtils.hasText(status) ? status.trim().toUpperCase() : "";
    if (!REPORT_STATUSES.contains(normalized)) {
      throw new IllegalArgumentException("지원하지 않는 신고 상태입니다.");
    }
    return normalized;
  }

  private String normalizeReportType(String reportType) {
    String normalized = StringUtils.hasText(reportType) ? reportType.trim().toUpperCase() : "";
    if (!PROPERTY_REPORT_TYPES.contains(normalized)) {
      throw new IllegalArgumentException("지원하지 않는 신고 유형입니다.");
    }
    return normalized;
  }
}
