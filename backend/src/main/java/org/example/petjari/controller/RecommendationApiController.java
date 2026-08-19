package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.service.RecommendationService;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class RecommendationApiController {

  private final RecommendationService recommendationService;
  private final UserRepository userRepository;

  @GetMapping("/recommendations")
  public ResponseEntity<?> recommendations(
      HttpServletRequest request,
      @RequestParam(defaultValue = "20") int limit,
      @RequestParam(required = false) String tradeType) {
    Optional<User> user = currentUser(request);
    if (user.isEmpty()) {
      return unauthorized();
    }
    return ResponseEntity.ok(
        recommendationService.recommend(user.get().getMemberId(), limit, tradeType));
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
