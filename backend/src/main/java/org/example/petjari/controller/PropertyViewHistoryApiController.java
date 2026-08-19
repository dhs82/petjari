package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.service.PropertyViewHistoryService;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PropertyViewHistoryApiController {

  private final PropertyViewHistoryService propertyViewHistoryService;
  private final UserRepository userRepository;

  @GetMapping("/me/recent-properties")
  public ResponseEntity<?> list(
      HttpServletRequest request, @RequestParam(defaultValue = "20") int limit) {
    Optional<User> user = currentUser(request);
    if (user.isEmpty()) {
      return unauthorized();
    }
    return ResponseEntity.ok(
        propertyViewHistoryService.findRecentProperties(user.get().getMemberId(), limit));
  }

  @PostMapping("/properties/{propertyId}/views")
  public ResponseEntity<?> record(HttpServletRequest request, @PathVariable long propertyId) {
    Optional<User> user = currentUser(request);
    if (user.isEmpty()) {
      return unauthorized();
    }

    try {
      propertyViewHistoryService.recordView(user.get().getMemberId(), propertyId);
      return ResponseEntity.noContent().build();
    } catch (IllegalArgumentException e) {
      return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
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
}
