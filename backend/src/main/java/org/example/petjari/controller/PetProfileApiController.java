package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.PetProfile;
import org.example.petjari.model.UserSession;
import org.example.petjari.service.PetProfileService;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/pet-profile")
@RequiredArgsConstructor
public class PetProfileApiController {

  private final PetProfileService petProfileService;

  @GetMapping
  public ResponseEntity<?> get(HttpServletRequest request) {
    Long userId = currentUserId(request);
    if (userId == null) {
      return unauthorized();
    }
    return ResponseEntity.ok(petProfileService.get(userId));
  }

  @PutMapping
  public ResponseEntity<?> save(
      HttpServletRequest request, @Valid @RequestBody PetProfile.Request petProfile) {
    Long userId = currentUserId(request);
    if (userId == null) {
      return unauthorized();
    }
    return ResponseEntity.ok(petProfileService.save(userId, petProfile));
  }

  private Long currentUserId(HttpServletRequest request) {
    UserSession user = WebSupport.currentUser(request);
    return user == null ? null : user.getMemberId();
  }

  private ResponseEntity<Map<String, String>> unauthorized() {
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(Map.of("message", "로그인이 필요한 서비스입니다."));
  }
}
