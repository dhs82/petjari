package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.service.AdminStatisticsService;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/statistics")
@RequiredArgsConstructor
public class AdminStatisticsApiController {

  private final AdminStatisticsService adminStatisticsService;
  private final UserRepository userRepository;

  @GetMapping
  public ResponseEntity<?> dashboard(HttpServletRequest request) {
    if (currentAdmin(request).isEmpty()) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN)
          .body(Map.of("message", "관리자만 통계를 확인할 수 있습니다."));
    }
    return ResponseEntity.ok(adminStatisticsService.findDashboard());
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
}
