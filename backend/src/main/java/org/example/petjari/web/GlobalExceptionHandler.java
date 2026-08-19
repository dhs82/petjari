package org.example.petjari.web;

import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 전역 예외 처리. 모든 에러를 {@code {code, message}} 형태(프론트가 읽는 message 키 유지)로 통일한다.
 *
 * <p>핵심: 입력값 문제(잘못된 형식·범위·제약 위반)는 400으로, 서버 내부 문제는 500으로 명확히 구분해 사용자가 "내 입력이 잘못됐는지, 서버가 문제인지"를 알 수
 * 있게 한다. 특히 DB 제약/범위 위반(DataIntegrityViolationException)이 그대로 500으로 새어 나가던 것을 400으로 내린다.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  /**
   * @Valid @RequestBody 검증 실패. 첫 번째 필드 메시지를 대표로 노출한다.
   */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<Map<String, Object>> handleBodyValidation(
      MethodArgumentNotValidException e) {
    FieldError first = e.getBindingResult().getFieldErrors().stream().findFirst().orElse(null);
    String message =
        first != null && first.getDefaultMessage() != null
            ? first.getDefaultMessage()
            : "입력값을 확인해주세요.";
    return body(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
  }

  /**
   * @Validated 메서드 파라미터(경로·쿼리) 제약 위반.
   */
  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<Map<String, Object>> handleConstraintViolation(
      ConstraintViolationException e) {
    String message =
        e.getConstraintViolations().stream()
            .map(v -> v.getMessage())
            .findFirst()
            .orElse("입력값을 확인해주세요.");
    return body(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
  }

  /** 본문 JSON 파싱 실패(깨진 JSON, 타입 불일치 — 예: 숫자 자리에 문자). */
  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<Map<String, Object>> handleUnreadable(HttpMessageNotReadableException e) {
    return body(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", "요청 형식이 올바르지 않습니다. 입력값을 확인해주세요.");
  }

  /** 경로·쿼리 파라미터 타입 불일치(예: 숫자 ID 자리에 문자). */
  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<Map<String, Object>> handleTypeMismatch(
      MethodArgumentTypeMismatchException e) {
    return body(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", "요청 파라미터 형식이 올바르지 않습니다.");
  }

  /**
   * DB 제약/범위 위반. 컬럼 길이·범위 초과(DECIMAL truncation 등)나 CHECK/UNIQUE 위반은 사용자 입력 문제이므로 400으로 내린다. 상세 원인은
   * 서버 로그에는 예외 종류만 남기고 사용자에게는 안전한 메시지를 준다. DB 드라이버의 상세 메시지는 SQL·입력값·PII를 포함할 수 있으므로 기록하지 않는다.
   */
  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<Map<String, Object>> handleDataIntegrity(
      DataIntegrityViolationException e) {
    log.warn("Data integrity constraint rejected request; type={}", e.getClass().getSimpleName());
    return body(
        HttpStatus.BAD_REQUEST,
        "DATA_CONSTRAINT_VIOLATION",
        "입력값이 허용 범위를 벗어났거나 제약 조건을 위반했습니다. 입력값을 확인해주세요.");
  }

  /** 도메인/서비스 계층의 입력 검증 실패. (컨트롤러가 직접 잡지 못한 것의 안전망) */
  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<Map<String, Object>> handleIllegalArgument(IllegalArgumentException e) {
    String message =
        e.getMessage() == null || e.getMessage().isBlank() ? "입력값을 확인해주세요." : e.getMessage();
    return body(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", message);
  }

  /**
   * 그 외 예기치 못한 런타임 오류. 예외 메시지와 스택에는 SQL·요청값·외부 URI가 포함될 수 있어 여기서는 안전한 타입만 기록한다. Spring MVC가 처리하는
   * 4xx(405/415/404/필수 파라미터 누락 등)는 ServletException 계열이라 여기 걸리지 않고 프레임워크가 올바른 상태로 응답한다.
   */
  @ExceptionHandler(RuntimeException.class)
  public ResponseEntity<Map<String, Object>> handleUnexpected(RuntimeException e) {
    log.error("Unhandled server error; type={}", e.getClass().getSimpleName());
    return body(
        HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "서버 오류가 발생했습니다. 잠시 후 다시 시도해주세요.");
  }

  private ResponseEntity<Map<String, Object>> body(HttpStatus status, String code, String message) {
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("code", code);
    payload.put("message", message);
    return ResponseEntity.status(status).body(payload);
  }
}
