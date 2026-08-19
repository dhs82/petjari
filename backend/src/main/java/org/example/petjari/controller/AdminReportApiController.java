package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.AdminReport;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.service.ReportService;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
public class AdminReportApiController {

  private final ReportService reportService;
  private final UserRepository userRepository;

  @GetMapping
  public ResponseEntity<?> list(
      HttpServletRequest request, @RequestParam(required = false) String status) {
    if (currentAdmin(request).isEmpty()) {
      return forbidden();
    }

    try {
      List<AdminReport.Summary> reports = reportService.findAdminReports(status);
      return ResponseEntity.ok(reports);
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }
  }

  @PatchMapping("/{reportId}/status")
  public ResponseEntity<?> updateStatus(
      HttpServletRequest request,
      @PathVariable long reportId,
      @RequestBody AdminReport.StatusUpdateRequest statusRequest) {
    return handleUpdateStatus(request, reportId, statusRequest);
  }

  @PutMapping("/{reportId}/status")
  public ResponseEntity<?> replaceStatus(
      HttpServletRequest request,
      @PathVariable long reportId,
      @RequestBody AdminReport.StatusUpdateRequest statusRequest) {
    return handleUpdateStatus(request, reportId, statusRequest);
  }

  private ResponseEntity<?> handleUpdateStatus(
      HttpServletRequest request, long reportId, AdminReport.StatusUpdateRequest statusRequest) {
    Optional<User> admin = currentAdmin(request);
    if (admin.isEmpty()) {
      return forbidden();
    }

    try {
      reportService.updateAdminStatus(admin.get().getMemberId(), reportId, statusRequest);
      return ResponseEntity.ok(Map.of("message", "신고 상태가 변경되었습니다."));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.status(statusForMutationError(e))
          .body(Map.of("message", e.getMessage()));
    }
  }

  private Optional<User> currentAdmin(HttpServletRequest request) {
    UserSession currentUser = WebSupport.currentUser(request);
    if (currentUser == null) {
      return Optional.empty();
    }

    Optional<User> user = userRepository.findById(currentUser.getId());
    if (user.isEmpty()) {
      WebSupport.logout(request);
      return Optional.empty();
    }
    return WebSupport.isAdmin(user.get()) ? user : Optional.empty();
  }

  private HttpStatus statusForMutationError(IllegalArgumentException e) {
    return e.getMessage().contains("찾을 수 없습니다") ? HttpStatus.NOT_FOUND : HttpStatus.BAD_REQUEST;
  }

  private ResponseEntity<Map<String, String>> forbidden() {
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .body(Map.of("message", "관리자만 신고를 처리할 수 있습니다."));
  }
}
