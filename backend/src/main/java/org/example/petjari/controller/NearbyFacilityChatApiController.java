package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.NearbyFacilityChat;
import org.example.petjari.model.UserSession;
import org.example.petjari.service.NearbyFacilityChatService;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/nearby-facilities/chat")
@RequiredArgsConstructor
public class NearbyFacilityChatApiController {

  private final NearbyFacilityChatService nearbyFacilityChatService;

  @PostMapping
  public ResponseEntity<?> chat(
      HttpServletRequest request, @RequestBody NearbyFacilityChat.Request chatRequest) {
    UserSession user = WebSupport.currentUser(request);
    if (user == null) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body(Map.of("message", "로그인이 필요한 서비스입니다."));
    }

    try {
      return ResponseEntity.ok(nearbyFacilityChatService.chat(chatRequest, user));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    } catch (IllegalStateException e) {
      return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
          .body(Map.of("message", e.getMessage()));
    }
  }
}
