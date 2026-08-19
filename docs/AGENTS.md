# docs/AGENTS.md — 문서 작업 자동 컨텍스트

> `docs/` 안에서 문서 작업을 하는 AI가 자동 로드하는 컨텍스트.
> 루트 [`../CLAUDE.md`](../CLAUDE.md) / [`../AGENTS.md`](../AGENTS.md)는 이미 로드되어 있다고 가정.

## 자동 로드 컨벤션

@conventions/documentation.md
@conventions/repo-structure.md
@conventions/naming.md

## 문서 작업 시 절대 약속

1. **새 문서 추가 전** → [`conventions/repo-structure.md`](conventions/repo-structure.md)의 "결정 트리" 적용. 위치가 모호하면 사용자에게 질문.
2. **파일명** → `kebab-case.md` (루트 메타 파일 제외)
3. **한 문서 한 주제** — 여러 주제 섞지 말 것
4. **같은 정보 중복 금지** — 정본을 정하고 다른 곳은 링크
5. **헤더 깊이 h4(`####`) 이상으로 내려가지 않는다** — 깊어지면 분해
6. **코드 블록 언어 명시** — ` ```java `, ` ```vue `, ` ```powershell `
7. **링크는 상대 경로** — 절대 경로/풀 URL 금지 (외부 리소스 제외)
8. **이미지는 [`assets/`](assets/) 아래** — 모든 다른 위치 금지

## 디렉터리별 책임 요약

| 디렉터리 | 둔다 | 안 둔다 |
|---|---|---|
| `product/` | 비전·차별점·핵심 기능 | FR ID 표 (requirements로) |
| `requirements/` | FR/LFR/NFR, 유스케이스 | 기술 결정 (architecture로) |
| `architecture/` | 기술 스택·ERD·구조 | .sql 파일 (database로) |
| `conventions/` | 코드·문서·git·이름 규칙 | 도메인 결정 (product/requirements로) |
| `ai/` | AI 사용·Claude Code 가이드 | 도구 설정 파일 (`.claude/`로) |
| `planning/` | WBS·로드맵 | 기능 정의 (requirements로) |
| `runbook/` | 실행·배포·장애 대응 절차 | 코드 스타일 (conventions로) |
| `database/` | .sql 스키마·시드·노트 | ERD 다이어그램 이미지 (assets로) |
| `assets/` | 이미지·다이어그램 | 본문 md (해당 디렉터리로) |

## 새 문서 작성 순서

1. 위치 결정 — `repo-structure.md` 결정 트리
2. 파일명 결정 — `naming.md` 파일명 규칙
3. 양식 — `documentation.md` 양식 (헤더, 인용 요약, 섹션 번호)
4. 같은 디렉터리 `README.md` 갱신 — 파일 목록에 추가
5. 인덱스(`docs/README.md`)도 영향 받으면 갱신

## 안티패턴

- "임시 위치"에 둠
- 본문 없이 헤더만 있는 placeholder
- 같은 내용을 여러 디렉터리에 복사
- 외부 도구 링크(노션/구글 시트)를 정본으로 — 일자 끊기면 내용 유실
- 출처 없는 인용
- "추후 작성"만 적고 미정 (대신 TODO 명시 + 일자)
