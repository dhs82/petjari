package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.AdminProperty;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.service.PropertyService;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/properties")
@RequiredArgsConstructor
public class AdminPropertyApiController {

  private final PropertyService propertyService;
  private final UserRepository userRepository;

  @GetMapping
  public ResponseEntity<?> list(
      HttpServletRequest req, @RequestParam(required = false) String status) {
    if (currentAdmin(req).isEmpty()) {
      return forbidden();
    }

    try {
      List<AdminProperty.Summary> properties = propertyService.findAdminManaged(status);
      return ResponseEntity.ok(properties);
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }
  }

  @PatchMapping("/{id}/status")
  public ResponseEntity<?> updateStatus(
      HttpServletRequest req,
      @PathVariable long id,
      @RequestBody AdminProperty.StatusUpdateRequest request) {
    return handleUpdateStatus(req, id, request);
  }

  @PutMapping("/{id}/status")
  public ResponseEntity<?> replaceStatus(
      HttpServletRequest req,
      @PathVariable long id,
      @RequestBody AdminProperty.StatusUpdateRequest request) {
    return handleUpdateStatus(req, id, request);
  }

  private ResponseEntity<?> handleUpdateStatus(
      HttpServletRequest req, long id, AdminProperty.StatusUpdateRequest request) {
    if (currentAdmin(req).isEmpty()) {
      return forbidden();
    }

    try {
      propertyService.updateAdminStatus(id, request);
      return ResponseEntity.ok(Map.of("message", "매물 상태가 변경되었습니다."));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.status(statusForMutationError(e))
          .body(Map.of("message", e.getMessage()));
    }
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<?> forceDelete(HttpServletRequest req, @PathVariable long id) {
    if (currentAdmin(req).isEmpty()) {
      return forbidden();
    }

    try {
      propertyService.forceDelete(id);
      return ResponseEntity.ok(Map.of("message", "매물이 강제 삭제되었습니다."));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
    }
  }

  private Optional<User> currentAdmin(HttpServletRequest req) {
    UserSession currentUser = WebSupport.currentUser(req);
    if (currentUser == null) {
      return Optional.empty();
    }

    Optional<User> user = userRepository.findById(currentUser.getId());
    if (user.isEmpty()) {
      WebSupport.logout(req);
      return Optional.empty();
    }
    return WebSupport.isAdmin(user.get()) ? user : Optional.empty();
  }

  private HttpStatus statusForMutationError(IllegalArgumentException e) {
    return e.getMessage().contains("찾을 수 없습니다") ? HttpStatus.NOT_FOUND : HttpStatus.BAD_REQUEST;
  }

  private ResponseEntity<Map<String, String>> forbidden() {
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .body(Map.of("message", "관리자만 매물 상태와 삭제를 처리할 수 있습니다."));
  }
}
