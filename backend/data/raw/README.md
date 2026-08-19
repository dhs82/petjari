# data/raw — 외부 데이터 원본의 로컬 적재 위치

공공데이터 원본 CSV/JSON/XML을 로컬에서 적재할 때 사용하는 경로입니다. 실제 원본과 개인정보·API 키는 커밋하지 않으며 `.gitignore`가 데이터 파일을 제외합니다.

## 현재 구현된 파일 적재

| 폴더 | API | 도메인 용도 |
|---|---|---|
| `school/` | `POST /api/ingest/school/load-file` | 일반 지역정보 `SCHOOL` |
| `store/` | `POST /api/ingest/store/load-file` | 일상 편의 `CONVENIENCE` |
| `subway/` | `POST /api/ingest/subway/load-file` | 대중교통 `SUBWAY` |
| `population/` | `POST /api/ingest/population/load-file` | 일반 지역 인구 통계 |

`/api/ingest/**`와 `/api/batch/**`는 ADMIN 권한이 필요합니다. 지원하지 않는 데이터셋의 경로를 임의로 가정하지 마세요.

## 펫 시설 데이터 원칙

펫 적합도에 사용하는 canonical 시설 종류는 `VETERINARY`, `WALKING_PARK`, `PET_SERVICE`, `CONVENIENCE`, `SUBWAY`입니다. 실제 원천이 동물병원·산책공간·펫서비스임을 확인한 데이터만 전용 종류로 적재합니다.

건강보험심사평가원 `HOSPITAL`은 사람 대상 일반 병원이고, `DISABLED_FACILITY`도 일반 지역정보입니다. 두 종류를 동물병원이나 펫 시설로 이름만 바꾸지 않으며 펫 적합도 계산에도 사용하지 않습니다. 현재 전용 펫 시설의 작은 개발 예시는 demo profile seed에 있고, 운영 데이터는 검증된 별도 원천을 이 계약에 맞춰 주입해야 합니다.

## 파일 규칙

1. 데이터셋별 하위 폴더에 넣고 원본 확장자를 유지합니다.
2. CP949/EUC-KR 또는 UTF-8 등 실제 인코딩을 확인합니다.
3. 새 원천은 작은 샘플과 실제 컬럼 명세로 파서를 먼저 검증합니다.
4. 원본 데이터, 학습 산출물, 운영 덤프는 Git에 추가하지 않습니다.
