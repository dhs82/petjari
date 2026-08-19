package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.service.ReportService;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportApiController {

  private final ReportService reportService;
  private final UserRepository userRepository;

  @GetMapping
  public ResponseEntity<?> list(HttpServletRequest request) {
    Optional<User> user = currentUser(request);
    if (user.isEmpty()) {
      return unauthorized();
    }
    if (!WebSupport.isAdmin(user.get())) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN)
          .body(Map.of("message", "관리자만 신고 목록을 조회할 수 있습니다."));
    }
    return ResponseEntity.ok(reportService.findCommunityReports());
  }

  @PostMapping("/properties/{propertyId}")
  public ResponseEntity<?> reportProperty(
      HttpServletRequest request,
      @PathVariable long propertyId,
      @RequestBody PropertyReportRequest reportRequest) {
    Optional<User> user = currentUser(request);
    if (user.isEmpty()) {
      return unauthorized();
    }

    try {
      reportService.createPropertyReport(
          user.get().getMemberId(), propertyId, reportRequest.reportType(), reportRequest.reason());
      return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("message", "신고가 접수되었습니다."));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }
  }

  private Optional<User> currentUser(HttpServletRequest request) {
    UserSession currentUser = WebSupport.currentUser(request);
    if (currentUser == null) {
      return Optional.empty();
    }

    Optional<User> user = userRepository.findById(currentUser.getId());
    if (user.isEmpty()) {
      WebSupport.logout(request);
    }
    return user;
  }

  private ResponseEntity<Map<String, String>> unauthorized() {
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(Map.of("message", "로그인이 필요한 서비스입니다."));
  }

  public record PropertyReportRequest(String reportType, String reason) {}
}
