package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.OfferForm;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.service.OfferService;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 역경매 제안 API. 중개사: 제안 가능 매물 조회 + 제안 전송 + 보낸 제안 조회. 집주인: 내 매물 + 받은 제안 조회 + 선택/거절. */
@RestController
@RequestMapping("/api/offers")
@RequiredArgsConstructor
public class OfferApiController {

  private final OfferService offerService;
  private final UserRepository userRepository;

  // ---- 중개사 ----

  @GetMapping("/available")
  public ResponseEntity<?> available(HttpServletRequest req) {
    Optional<User> agent = currentAgent(req);
    if (agent.isEmpty()) {
      return forbidden("중개사만 제안할 수 있습니다.");
    }
    return ResponseEntity.ok(offerService.availableForAgent(agent.get().getMemberId()));
  }

  @GetMapping("/sent")
  public ResponseEntity<?> sent(HttpServletRequest req) {
    Optional<User> agent = currentAgent(req);
    if (agent.isEmpty()) {
      return forbidden("중개사만 제안할 수 있습니다.");
    }
    return ResponseEntity.ok(offerService.sentByAgent(agent.get().getMemberId()));
  }

  @PostMapping
  public ResponseEntity<?> submit(
      HttpServletRequest req, @Valid @RequestBody OfferForm.Request body) {
    Optional<User> agent = currentAgent(req);
    if (agent.isEmpty()) {
      return forbidden("중개사만 제안할 수 있습니다.");
    }
    try {
      offerService.submitOffer(agent.get().getMemberId(), WebSupport.isAdmin(agent.get()), body);
      return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("message", "제안을 보냈습니다."));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }
  }

  // ---- 집주인 ----

  @GetMapping("/received")
  public ResponseEntity<?> received(HttpServletRequest req) {
    Optional<User> user = currentUser(req);
    if (user.isEmpty()) {
      return forbidden("로그인이 필요합니다.");
    }
    return ResponseEntity.ok(offerService.ownerProperties(user.get().getMemberId()));
  }

  @GetMapping("/received/{propertyId}")
  public ResponseEntity<?> receivedForProperty(
      HttpServletRequest req, @PathVariable long propertyId) {
    Optional<User> user = currentUser(req);
    if (user.isEmpty()) {
      return forbidden("로그인이 필요합니다.");
    }
    try {
      List<Map<String, Object>> offers =
          offerService.offersForOwnerProperty(user.get().getMemberId(), propertyId);
      return ResponseEntity.ok(offers);
    } catch (IllegalArgumentException e) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", e.getMessage()));
    }
  }

  @PostMapping("/{offerId}/select")
  public ResponseEntity<?> select(HttpServletRequest req, @PathVariable long offerId) {
    return decide(req, offerId, true);
  }

  @PostMapping("/{offerId}/reject")
  public ResponseEntity<?> reject(HttpServletRequest req, @PathVariable long offerId) {
    return decide(req, offerId, false);
  }

  private ResponseEntity<?> decide(HttpServletRequest req, long offerId, boolean select) {
    Optional<User> user = currentUser(req);
    if (user.isEmpty()) {
      return forbidden("로그인이 필요합니다.");
    }
    try {
      if (select) {
        offerService.selectOffer(user.get().getMemberId(), offerId);
        return ResponseEntity.ok(Map.of("message", "제안을 선택했습니다."));
      }
      offerService.rejectOffer(user.get().getMemberId(), offerId);
      return ResponseEntity.ok(Map.of("message", "제안을 거절했습니다."));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
    }
  }

  // ---- 공통 ----

  private Optional<User> currentUser(HttpServletRequest req) {
    UserSession session = WebSupport.currentUser(req);
    if (session == null) {
      return Optional.empty();
    }
    Optional<User> user = userRepository.findById(session.getId());
    if (user.isEmpty()) {
      WebSupport.logout(req);
    }
    return user;
  }

  private Optional<User> currentAgent(HttpServletRequest req) {
    return currentUser(req).filter(u -> "AGENT".equals(u.getRole()) || "ADMIN".equals(u.getRole()));
  }

  private ResponseEntity<Map<String, String>> forbidden(String message) {
    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", message));
  }
}
