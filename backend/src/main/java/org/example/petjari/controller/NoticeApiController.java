package org.example.petjari.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.petjari.model.Notice;
import org.example.petjari.model.User;
import org.example.petjari.model.UserSession;
import org.example.petjari.repository.NoticeRepository;
import org.example.petjari.repository.UserRepository;
import org.example.petjari.web.WebSupport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notices")
@RequiredArgsConstructor
public class NoticeApiController {

  private final NoticeRepository noticeRepository;
  private final UserRepository userRepository;

  @GetMapping
  public Object list(@RequestParam(required = false) String keyword) {
    return noticeRepository.search(WebSupport.trim(keyword));
  }

  @GetMapping("/{id}")
  public ResponseEntity<?> detail(
      @PathVariable long id, @RequestParam(defaultValue = "true") boolean incrementViews) {
    Optional<Notice> notice =
        incrementViews ? noticeRepository.incrementViews(id) : noticeRepository.findById(id);
    return notice
        .<ResponseEntity<?>>map(ResponseEntity::ok)
        .orElseGet(() -> error(HttpStatus.NOT_FOUND, "공지사항을 찾을 수 없습니다."));
  }

  @PostMapping
  public ResponseEntity<?> create(HttpServletRequest req, @RequestBody NoticeRequest request) {
    ResponseEntity<Map<String, String>> denied = adminDenied(req);
    if (denied != null) {
      return denied;
    }

    String title = WebSupport.trim(request.title());
    String content = WebSupport.trim(request.content());
    if (title.isBlank() || content.isBlank()) {
      return error(HttpStatus.BAD_REQUEST, "제목과 내용을 모두 입력해주세요.");
    }

    String category = categoryOf(request.category());
    Notice created = noticeRepository.create(title, content, category);
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(Map.of("message", "공지사항이 등록되었습니다.", "notice", created));
  }

  @PutMapping("/{id}")
  public ResponseEntity<?> update(
      HttpServletRequest req, @PathVariable long id, @RequestBody NoticeRequest request) {
    ResponseEntity<Map<String, String>> denied = adminDenied(req);
    if (denied != null) {
      return denied;
    }

    String title = WebSupport.trim(request.title());
    String content = WebSupport.trim(request.content());
    if (title.isBlank() || content.isBlank()) {
      return error(HttpStatus.BAD_REQUEST, "제목과 내용을 모두 입력해주세요.");
    }
    if (noticeRepository.findById(id).isEmpty()) {
      return error(HttpStatus.NOT_FOUND, "공지사항을 찾을 수 없습니다.");
    }

    noticeRepository.update(id, title, content, categoryOf(request.category()));
    return ResponseEntity.ok(Map.of("message", "공지사항이 수정되었습니다."));
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<?> delete(HttpServletRequest req, @PathVariable long id) {
    ResponseEntity<Map<String, String>> denied = adminDenied(req);
    if (denied != null) {
      return denied;
    }
    noticeRepository.delete(id);
    return ResponseEntity.ok(Map.of("message", "공지사항이 삭제되었습니다."));
  }

  private ResponseEntity<Map<String, String>> unauthorized() {
    return error(HttpStatus.UNAUTHORIZED, "로그인이 필요한 서비스입니다.");
  }

  /** Security 필터가 비활성인 테스트나 직접 호출에서도 공지 쓰기 권한을 방어한다. */
  private ResponseEntity<Map<String, String>> adminDenied(HttpServletRequest request) {
    UserSession session = WebSupport.currentUser(request);
    if (session == null) {
      return unauthorized();
    }
    Optional<User> user = userRepository.findById(session.getId());
    if (user.isEmpty()) {
      WebSupport.logout(request);
      return unauthorized();
    }
    return WebSupport.isAdmin(user.get())
        ? null
        : error(HttpStatus.FORBIDDEN, "관리자만 공지사항을 관리할 수 있습니다.");
  }

  private ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
    return ResponseEntity.status(status).body(Map.of("message", message));
  }

  // 분류 미선택 시 기본값
  private String categoryOf(String category) {
    String trimmed = WebSupport.trim(category);
    return trimmed.isBlank() ? "자유" : trimmed;
  }

  public record NoticeRequest(String title, String content, String category) {}
}
