package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.service.FavoriteService;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/favorites")
@RequiredArgsConstructor
public class FavoriteApiController {

  private final FavoriteService favoriteService;
  private final UserRepository userRepository;

  @GetMapping
  public ResponseEntity<?> list(HttpServletRequest request) {
    Optional<User> user = currentUser(request);
    if (user.isEmpty()) {
      return unauthorized();
    }
    return ResponseEntity.ok(favoriteService.findProperties(user.get().getMemberId()));
  }

  @GetMapping("/property-ids")
  public ResponseEntity<?> propertyIds(HttpServletRequest request) {
    Optional<User> user = currentUser(request);
    if (user.isEmpty()) {
      return unauthorized();
    }
    return ResponseEntity.ok(
        Map.of("propertyIds", favoriteService.findPropertyIds(user.get().getMemberId())));
  }

  @PostMapping("/{propertyId}")
  public ResponseEntity<?> add(HttpServletRequest request, @PathVariable long propertyId) {
    Optional<User> user = currentUser(request);
    if (user.isEmpty()) {
      return unauthorized();
    }

    try {
      boolean added = favoriteService.add(user.get().getMemberId(), propertyId);
      if (!added) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(Map.of("message", "이미 등록된 관심매물입니다."));
      }
      return ResponseEntity.status(HttpStatus.CREATED)
          .body(Map.of("message", "관심매물로 등록했습니다.", "propertyId", propertyId));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }
  }

  @DeleteMapping("/{propertyId}")
  public ResponseEntity<?> delete(HttpServletRequest request, @PathVariable long propertyId) {
    Optional<User> user = currentUser(request);
    if (user.isEmpty()) {
      return unauthorized();
    }
    favoriteService.delete(user.get().getMemberId(), propertyId);
    return ResponseEntity.ok(Map.of("message", "관심매물에서 삭제했습니다."));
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
