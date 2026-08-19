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
import org.example.petjari.security.JwtTokenProvider;
import org.example.petjari.security.LoginAttemptThrottle;
import org.example.petjari.util.ValidationRules;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthApiController {

  private final UserRepository userRepository;
  private final AuthenticationManager authenticationManager;
  private final PasswordEncoder passwordEncoder;
  private final JwtTokenProvider jwtTokenProvider;
  private final LoginAttemptThrottle loginAttemptThrottle;

  @GetMapping("/me")
  public Map<String, Object> me(HttpServletRequest req) {
    UserSession currentUser = WebSupport.currentUser(req);
    Map<String, Object> payload = new LinkedHashMap<>();
    Optional<User> user =
        currentUser == null ? Optional.empty() : userRepository.findById(currentUser.getId());
    if (currentUser != null && user.isEmpty()) {
      WebSupport.logout(req);
    }
    payload.put("authenticated", user.isPresent());
    payload.put("user", user.map(this::toSession).orElse(null));
    return payload;
  }

  @PostMapping("/login")
  public ResponseEntity<?> login(@RequestBody LoginRequest request) {
    String loginId = firstNonBlank(WebSupport.trim(request.email()), WebSupport.trim(request.id()));
    String password = WebSupport.trim(request.password());
    if (loginId.isBlank() || password.isBlank()) {
      return error(HttpStatus.BAD_REQUEST, "이메일과 비밀번호를 입력해주세요.");
    }
    if (loginAttemptThrottle.isBlocked(loginId)) {
      return tooManyLoginAttempts();
    }

    try {
      authenticationManager.authenticate(
          new UsernamePasswordAuthenticationToken(loginId, password));
    } catch (AuthenticationException e) {
      if (loginAttemptThrottle.recordFailure(loginId)) {
        return tooManyLoginAttempts();
      }
      return error(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 일치하지 않습니다.");
    }
    Optional<User> user = userRepository.findById(loginId);
    if (user.isEmpty()) {
      if (loginAttemptThrottle.recordFailure(loginId)) {
        return tooManyLoginAttempts();
      }
      return error(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 일치하지 않습니다.");
    }
    loginAttemptThrottle.recordSuccess(loginId);
    userRepository.touchLastLogin(loginId);

    UserSession session = toSession(user.get());
    JwtTokenProvider.IssuedToken token = jwtTokenProvider.issue(session);
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("message", "로그인되었습니다.");
    payload.put("user", session);
    payload.put("accessToken", token.accessToken());
    payload.put("tokenType", token.tokenType());
    payload.put("expiresIn", token.expiresIn());
    return ResponseEntity.ok(payload);
  }

  @PostMapping("/signup")
  public ResponseEntity<?> signup(@Valid @RequestBody SignupRequest request) {
    // 필드 형식(비밀번호 강도·휴대폰·이름 길이)은 SignupRequest의 Bean Validation에서 처리.
    // 여기서는 email/id 이중성·이메일 형식·공개 가입 역할 화이트리스트·중복 같은 교차/DB 의존 규칙만 본다.
    String email = firstNonBlank(WebSupport.trim(request.email()), WebSupport.trim(request.id()));
    String password = WebSupport.trim(request.password());
    String name = WebSupport.trim(request.name());
    String phone = WebSupport.trim(request.phone());
    String role = normalizeRole(request.role());

    if (email.isBlank()) {
      return error(HttpStatus.BAD_REQUEST, "필수 항목을 모두 입력해주세요.");
    }
    if (role.isBlank()) {
      return error(HttpStatus.BAD_REQUEST, "공개 회원가입은 일반 회원(USER)만 가능합니다.");
    }
    if (!email.matches(ValidationRules.EMAIL)) {
      return error(HttpStatus.BAD_REQUEST, "올바른 이메일 형식을 입력해주세요.");
    }
    if (userRepository.existsById(email)) {
      return error(HttpStatus.CONFLICT, "이미 사용 중인 이메일입니다.");
    }

    User user = new User();
    user.setEmail(email);
    user.setPasswordHash(passwordEncoder.encode(password));
    user.setName(name);
    user.setPhone(phone);
    user.setRole(role);
    user.setStatus("ACTIVE");
    userRepository.save(user);
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(Map.of("message", "회원가입이 완료되었습니다. 로그인해주세요."));
  }

  @PostMapping("/find-password")
  public ResponseEntity<?> findPassword(
      @RequestBody(required = false) FindPasswordRequest ignoredRequest) {
    // 검증된 메일/SMS 전달 채널 없이 PII만으로 비밀번호를 변경하거나 평문 임시 비밀번호를 응답하지 않는다.
    // 계정 존재 여부도 누출하지 않도록 입력과 무관하게 같은 generic 응답을 반환한다.
    return error(HttpStatus.NOT_IMPLEMENTED, "안전한 비밀번호 복구 채널이 아직 제공되지 않습니다.");
  }

  @PostMapping("/logout")
  public Map<String, String> logout(HttpServletRequest req) {
    WebSupport.logout(req);
    return Map.of("message", "로그아웃되었습니다.");
  }

  private ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
    return ResponseEntity.status(status).body(Map.of("message", message));
  }

  private ResponseEntity<Map<String, String>> tooManyLoginAttempts() {
    return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
        .header("Retry-After", Long.toString(loginAttemptThrottle.retryAfterSeconds()))
        .body(Map.of("message", "로그인 시도가 너무 많습니다. 잠시 후 다시 시도해주세요."));
  }

  private UserSession toSession(User user) {
    UserSession session =
        new UserSession(user.getId(), user.getName(), user.getRoles().stream().toList());
    session.setMemberId(user.getMemberId());
    return session;
  }

  private String normalizeRole(String role) {
    String normalized = WebSupport.trim(role).toUpperCase();
    return switch (normalized) {
        // AGENT/ADMIN은 공개 가입으로 발급하지 않고, 기존 관리자가 회원 역할 관리 API에서만 부여한다.
      case "USER" -> normalized;
      default -> "";
    };
  }

  private String firstNonBlank(String first, String second) {
    return !first.isBlank() ? first : second;
  }

  public record LoginRequest(String id, String email, String password) {}

  public record SignupRequest(
      String id,
      String email,
      @NotBlank(message = "비밀번호를 입력해주세요.")
          @Pattern(regexp = ValidationRules.PASSWORD, message = "비밀번호는 영문과 숫자를 조합해 8자 이상이어야 합니다.")
          String password,
      @NotBlank(message = "이름을 입력해주세요.")
          @Size(max = ValidationRules.NAME_MAX, message = "이름은 50자 이내로 입력해주세요.")
          String name,
      @NotBlank(message = "전화번호를 입력해주세요.")
          @Pattern(
              regexp = ValidationRules.PHONE,
              message = "올바른 휴대폰 번호를 입력해주세요. (예: 010-1234-5678)")
          String phone,
      String role) {

    /** 검증 전에 공백을 제거해 @Pattern/@Size 가 정규화된 값을 보게 한다. */
    public SignupRequest {
      id = WebSupport.trim(id);
      email = WebSupport.trim(email);
      password = WebSupport.trim(password);
      name = WebSupport.trim(name);
      phone = WebSupport.trim(phone);
      role = WebSupport.trim(role);
    }
  }

  public record FindPasswordRequest(String name, String id, String email, String phone) {}
}
