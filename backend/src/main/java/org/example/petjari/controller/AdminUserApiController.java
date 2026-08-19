package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.AdminUser;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.service.AdminUserService;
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
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserApiController {

  private final AdminUserService adminUserService;
  private final UserRepository userRepository;

  @GetMapping
  public ResponseEntity<?> list(
      HttpServletRequest req, @RequestParam(required = false) String role) {
    if (currentAdmin(req).isEmpty()) {
      return forbidden();
    }

    try {
      List<AdminUser.Summary> users = adminUserService.findUsers(role);
      return ResponseEntity.ok(users);
    } catch (IllegalArgumentException e) {
      return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }
  }

  @PatchMapping("/{memberId}/role")
  public ResponseEntity<?> updateRole(
      HttpServletRequest req,
      @PathVariable long memberId,
      @RequestBody AdminUser.RoleUpdateRequest request) {
    return handleUpdateRole(req, memberId, request);
  }

  @PutMapping("/{memberId}/role")
  public ResponseEntity<?> replaceRole(
      HttpServletRequest req,
      @PathVariable long memberId,
      @RequestBody AdminUser.RoleUpdateRequest request) {
    return handleUpdateRole(req, memberId, request);
  }

  private ResponseEntity<?> handleUpdateRole(
      HttpServletRequest req, long memberId, AdminUser.RoleUpdateRequest request) {
    Optional<User> admin = currentAdmin(req);
    if (admin.isEmpty()) {
      return forbidden();
    }

    try {
      adminUserService.updateRole(admin.get().getMemberId(), memberId, request);
      return ResponseEntity.ok(Map.of("message", "회원 권한이 변경되었습니다."));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.status(statusForMutationError(e))
          .body(Map.of("message", e.getMessage()));
    }
  }

  @DeleteMapping("/{memberId}")
  public ResponseEntity<?> forceDelete(HttpServletRequest req, @PathVariable long memberId) {
    Optional<User> admin = currentAdmin(req);
    if (admin.isEmpty()) {
      return forbidden();
    }

    try {
      adminUserService.forceDelete(admin.get().getMemberId(), memberId);
      return ResponseEntity.ok(Map.of("message", "회원이 강제 삭제되었습니다."));
    } catch (IllegalArgumentException e) {
      return ResponseEntity.status(statusForMutationError(e))
          .body(Map.of("message", e.getMessage()));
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
        .body(Map.of("message", "관리자만 회원 권한과 삭제를 처리할 수 있습니다."));
  }
}
