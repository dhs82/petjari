# 백엔드 코드 컨벤션 (Java / Spring Boot)

> Java 21, Spring Boot 3.4, Maven 기준. 코드 스타일·계층 분리·예외/로그·테스트 디폴트.

## 1. 계층 구조 (필수)

```text
Controller  ← HTTP 요청/응답, 입력 검증, DTO 변환
   ↓
Service     ← 비즈니스 로직, 트랜잭션 경계
   ↓
Repository  ← DB 접근 (JDBC/MyBatis/JPA)
   ↓
Database
```

- Controller가 Repository를 직접 부르지 않는다 — 반드시 Service 경유
- Service 간 호출은 허용. 단, 순환 의존 금지
- DTO ↔ Entity 변환은 Service 또는 별도 Mapper에서

## 2. 클래스/메서드 크기

- 클래스: **300줄 이내** 권장. 넘으면 분리 검토
- 메서드: **30줄 이내** 권장. 한 메서드는 한 가지 일
- 매개변수: 4개 초과 시 DTO/Builder 도입 검토

## 3. 주석

기본은 주석 없음. 다음 경우만 작성:
- 공개 API (`@RestController`의 메서드 등) — Javadoc
- 비자명한 알고리즘 (예: KMP, 점수 산식)
- 회피한 우회/제한이 있을 때 (외부 API 버그 등)

WHAT은 코드가 말한다. WHY만 적는다.

## 4. Lombok

- `@Getter`, `@Setter`, `@RequiredArgsConstructor`: 적극 사용
- `@Data`: 가급적 피함 — `equals`/`hashCode` 자동 생성이 Entity에 위험
- Entity는 `@Getter` + 명시적 `@AllArgsConstructor` 권장
- DTO는 `record` 우선 검토 (Java 21)

## 5. 의존성 주입

생성자 주입만 사용. `@Autowired` 필드 주입 금지.

```java
@Service
@RequiredArgsConstructor
public class PropertyService {
    private final PropertyRepository propertyRepository;
    private final PetFitScoreCalculator scoreCalculator;
    // ...
}
```

## 6. 예외 처리

### 6-1. 도메인 예외
`RuntimeException`을 상속한 커스텀 예외 정의:

```java
public class PropertyNotFoundException extends RuntimeException {
    public PropertyNotFoundException(String id) {
        super("Property not found: " + id);
    }
}
```

### 6-2. 전역 처리
`@RestControllerAdvice`에서 ResponseEntity로 변환:

```java
@ExceptionHandler(PropertyNotFoundException.class)
public ResponseEntity<ErrorResponse> handle(PropertyNotFoundException e) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(new ErrorResponse("PROPERTY_NOT_FOUND", e.getMessage()));
}
```

### 6-3. 응답 표준
모든 에러는 다음 형식:
```json
{ "code": "PROPERTY_NOT_FOUND", "message": "Property not found: xxx" }
```

## 7. 로깅

`org.slf4j.Logger` 사용. `System.out.println` 금지.

```java
private static final Logger log = LoggerFactory.getLogger(PropertyService.class);

log.info("Property created: id={}", id);
log.error("Score calculation failed", e);
```

레벨:
- `error`: 사용자 영향 있는 실패
- `warn`: 의심스럽지만 처리됨
- `info`: 주요 비즈니스 이벤트
- `debug`: 개발 중 상세

## 8. 트랜잭션

- 읽기: `@Transactional(readOnly = true)`
- 쓰기: `@Transactional`
- Service 메서드에 명시. Controller/Repository에는 두지 않는다
- 외부 API 호출(HTTP)을 트랜잭션 안에 두지 말 것 (커넥션 점유)

## 9. 검증

DTO에 `jakarta.validation` 어노테이션:
```java
public record CreatePropertyRequest(
    @NotBlank String title,
    @NotNull PropertyType propertyType,
    @Positive Long depositAmount
) {}
```

Controller에서 `@Valid`로 활성화:
```java
@PostMapping
public PropertyResponse create(@Valid @RequestBody CreatePropertyRequest request) { ... }
```

## 10. Security / 인증

- 비밀번호는 반드시 BCrypt 해시 (`PasswordEncoder`)
- Spring Security 6 기준 SecurityFilterChain Bean 등록
- 인증은 JWT Bearer 토큰 기반으로 처리한다. API는 `Authorization: Bearer <accessToken>` 헤더를 읽고 서버 세션에 인증 상태를 저장하지 않는다.

## 11. 외부 설정

- 비밀(API Key, DB 비밀번호)은 `application.yml`에 직접 두지 말 것
- `.env` 또는 환경 변수로 외부화, `application.yml`에서 `${ENV_VAR}` 참조
- `application-local.yml`, `application-prod.yml` 프로파일 분리

## 12. 테스트 (요약, 상세는 [`testing.md`](testing.md))

- 단위 테스트: `<클래스>Test` — Mockito 사용
- 통합 테스트: `<클래스>IT` — `@SpringBootTest`
- 모든 Service 메서드는 최소 1 테스트
- Controller는 `@WebMvcTest` + `MockMvc`
- 테스트는 빠르게. 통합 테스트가 1초를 넘으면 분해 고려

## 13. 자주 묻는 결정

| 상황 | 답 |
|---|---|
| DTO를 만들까, Entity 그대로 쓸까 | DTO 분리. Entity는 영속성, DTO는 API 응답 |
| `Optional` 반환 vs 예외 | 정상적으로 "없을 수 있음"이면 `Optional`. 호출자가 "있어야 함"이면 예외 |
| `Stream` vs `for` | 가독성 우선. 간단한 변환은 Stream, 부수효과 많으면 for |
| 정적 메서드 vs 빈 | 상태 없으면 정적 OK. 의존성 주입 필요하면 빈 |
| `var` 사용 | 우변이 명백할 때만 (Java 11+) |

## 14. 안티패턴 (피할 것)

- Controller에서 Repository 직접 호출
- Service 메서드 안 트랜잭션 없이 여러 DB 쓰기
- 예외 무시 (`catch (Exception e) {}`)
- 로그 없이 에러 삼키기
- DTO 없이 Entity를 JSON으로 직접 반환 (순환 참조·민감 정보 노출 위험)
- `Date`/`Calendar` 사용 (`LocalDateTime`/`Instant` 사용)
- `String` 결합으로 SQL 만들기 (PreparedStatement 또는 ORM)
