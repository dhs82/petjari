package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.service.AccountDeletionService;
import org.example.petjari.util.ValidationRules;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/member")
@RequiredArgsConstructor
public class MemberApiController {

  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private final AccountDeletionService accountDeletionService;

  @GetMapping
  public ResponseEntity<?> getMember(HttpServletRequest req) {
    Optional<User> user = currentUser(req);
    if (user.isEmpty()) {
      return unauthorized();
    }
    return ResponseEntity.ok(toProfile(user.get()));
  }

  @PutMapping
  public ResponseEntity<?> updateMember(
      HttpServletRequest req, @Valid @RequestBody UpdateMemberRequest request) {
    Optional<User> user = currentUser(req);
    if (user.isEmpty()) {
      return unauthorized();
    }

    // 이름·전화번호 형식은 UpdateMemberRequest의 Bean Validation에서 처리.
    // 비밀번호 변경은 조건부(입력 시에만) + 현재 비밀번호 일치 확인이라 여기서 본다.
    String name = WebSupport.trim(request.name());
    String phone = WebSupport.trim(request.phone());
    String currentPassword = WebSupport.trim(request.currentPassword());
    String newPassword = WebSupport.trim(request.newPassword());
    if (!newPassword.isBlank()) {
      if (currentPassword.isBlank()) {
        return error(HttpStatus.BAD_REQUEST, "현재 비밀번호를 입력해주세요.");
      }
      if (!passwordEncoder.matches(currentPassword, user.get().getPasswordHash())) {
        return error(HttpStatus.BAD_REQUEST, "현재 비밀번호가 일치하지 않습니다.");
      }
      if (!newPassword.matches(ValidationRules.PASSWORD)) {
        return error(HttpStatus.BAD_REQUEST, "새 비밀번호는 영문과 숫자를 조합해 8자 이상이어야 합니다.");
      }
    }

    User target = user.get();
    if (!newPassword.isBlank()) {
      target.setPasswordHash(passwordEncoder.encode(newPassword));
    }
    target.setName(name);
    target.setPhone(phone);
    userRepository.update(target, !newPassword.isBlank());
    UserSession updatedSession =
        new UserSession(target.getId(), target.getName(), target.getRoles().stream().toList());
    updatedSession.setMemberId(target.getMemberId());
    return ResponseEntity.ok(
        Map.of("message", "회원 정보가 수정되었습니다.", "member", toProfile(target), "user", updatedSession));
  }

  @DeleteMapping
  public ResponseEntity<?> deleteMember(HttpServletRequest req) {
    Optional<User> user = currentUser(req);
    if (user.isEmpty()) {
      return unauthorized();
    }
    accountDeletionService.withdraw(user.get().getMemberId());
    WebSupport.logout(req);
    return ResponseEntity.ok(Map.of("message", "회원 탈퇴가 완료되었습니다."));
  }

  private Optional<User> currentUser(HttpServletRequest req) {
    UserSession currentUser = WebSupport.currentUser(req);
    if (currentUser == null) {
      return Optional.empty();
    }
    Optional<User> user = userRepository.findById(currentUser.getId());
    if (user.isEmpty()) {
      WebSupport.logout(req);
    }
    return user;
  }

  private Map<String, Object> toProfile(User user) {
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("id", user.getId());
    payload.put("email", user.getEmail());
    payload.put("name", user.getName());
    payload.put("phone", user.getPhone() == null ? "" : user.getPhone());
    payload.put("role", user.getRole());
    payload.put("status", user.getStatus());
    return payload;
  }

  private ResponseEntity<Map<String, String>> unauthorized() {
    return error(HttpStatus.UNAUTHORIZED, "로그인이 필요한 서비스입니다.");
  }

  private ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
    return ResponseEntity.status(status).body(Map.of("message", message));
  }

  public record UpdateMemberRequest(
      String currentPassword,
      String newPassword,
      @NotBlank(message = "이름을 입력해주세요.")
          @Size(max = ValidationRules.NAME_MAX, message = "이름은 50자 이내로 입력해주세요.")
          String name,
      @NotBlank(message = "전화번호를 입력해주세요.")
          @Pattern(
              regexp = ValidationRules.PHONE,
              message = "올바른 휴대폰 번호를 입력해주세요. (예: 010-1234-5678)")
          String phone) {

    /** 검증 전에 공백을 제거해 @Pattern/@Size 가 정규화된 값을 보게 한다. */
    public UpdateMemberRequest {
      currentPassword = WebSupport.trim(currentPassword);
      newPassword = WebSupport.trim(newPassword);
      name = WebSupport.trim(name);
      phone = WebSupport.trim(phone);
    }
  }
}
