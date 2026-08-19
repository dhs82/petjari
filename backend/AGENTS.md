# backend/AGENTS.md — 백엔드 작업 자동 컨텍스트

> 백엔드(Spring Boot) 디렉터리에 진입한 AI 세션이 자동 로드하는 컨텍스트.
> 루트 [`../CLAUDE.md`](../CLAUDE.md) / [`../AGENTS.md`](../AGENTS.md)는 이미 로드되어 있다고 가정.

## 자동 로드 컨벤션

@../docs/conventions/code-backend.md
@../docs/conventions/naming.md
@../docs/conventions/testing.md
@../docs/architecture/tech-stack.md

## 백엔드 작업 시 절대 약속

1. **계층 분리** Controller → Service → Repository — 건너뛰지 않는다
2. **생성자 주입** — `@RequiredArgsConstructor` 또는 명시적. 필드 주입 금지
3. **DTO와 Entity 분리** — Entity를 JSON으로 직접 반환하지 않는다
4. **`@Transactional`은 Service에만** — Controller/Repository에 두지 않는다
5. **SLF4J 로깅** — `System.out.println` 금지
6. **검증은 `jakarta.validation` + `@Valid`** — Controller에서 활성화
7. **예외는 `@RestControllerAdvice`로 통합 처리** — 응답 형식 `{ "code": "...", "message": "..." }`
8. **새 클래스는 `org.example.petjari` 하위** — 패키지: `controller`, `service`, `repository`, `model`, `util`, `web`, `config`, `exception`

## 빌드·테스트 (Maven)

| 명령 | 효과 |
|---|---|
| `mvn compile` | 컴파일만 |
| `mvn test` | 단위/통합 테스트 |
| `mvn spotless:check` | 포맷 위반 검사 |
| `mvn spotless:apply` | 포맷 자동 적용 |
| `mvn package` | 빌드 (포맷 검사 + 테스트 통과 시) |

**`mvn package`는 Spotless 위반 시 실패**. 코드 푸시 전에 로컬에서 `mvn package`가 통과하는지 확인.

## 테스트 위치

```text
backend/src/test/java/org/example/petjari/
├── service/      단위 (Mockito)
├── controller/   웹 계층 (@WebMvcTest + MockMvc)
├── repository/   DB 계층
└── integration/  통합 (@SpringBootTest)
```

테스트 이름: `<클래스>Test.java`(단위), `<클래스>IT.java`(통합).

## 자주 묻는 결정 (Java)

| 상황 | 답 |
|---|---|
| DTO vs Entity 반환 | DTO 분리. Entity는 영속성, DTO는 API 응답 |
| Optional vs 예외 | 정상적으로 "없음" 가능하면 Optional. 호출자가 "있어야 함"이면 예외 |
| Lombok `@Data` | 가급적 피함 — Entity에 위험. `@Getter` + 명시적 생성자 권장 |
| `var` 사용 | 우변이 명백할 때만 |
| 정적 메서드 vs 빈 | 상태 없고 의존성 없으면 정적, 그 외 빈 |

## 안티패턴

- Controller에서 Repository 직접 호출
- 트랜잭션 없이 여러 DB 쓰기
- `catch (Exception e) {}` 예외 삼키기
- `String` 결합으로 SQL 만들기 (PreparedStatement/ORM 사용)
- `Date`/`Calendar` (대신 `LocalDateTime`/`Instant`)
