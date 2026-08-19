> [!WARNING]
> 역사자료: 펫자리 리팩터링 이전 기준선입니다. 현재 제품·API·DB 계약으로 사용하지 마세요.

# YOLO 옵션 탐지 설계 발전 과정 발표 요약

> 마루가 매물 등록자의 가전·가구 옵션 수동 체크를 줄이기 위해 YOLO 기반 사진 옵션 탐지를 도입하고, 프론트·백엔드·DB 저장 흐름으로 연결한 과정을 발표용으로 정리한다.

## 1. 한 줄 결론

마루의 YOLO 설계는 **등록자가 냉장고·세탁기·에어컨 같은 옵션을 직접 체크하던 방식**에서, **매물 사진을 분석해 6개 옵션 후보를 자동 체크하고 사용자가 검수하는 방식**으로 발전했다.

핵심은 YOLO 모델 자체보다 **사진 업로드 → 백엔드 프록시 → ai-service 추론 → 옵션 자동 체크 → `AI_DETECTED`와 confidence 저장**까지 이어지는 등록 흐름을 만든 것이다.

## 2. 핵심 숫자

기준: 2026-06-23, 로컬 `ai-service`, `backend`, `frontend` 소스와 로컬 AI 서버 `http://localhost:8001` warm 상태 실측.

| 지표 | 값 |
| ---- | --: |
| 현재 YOLO serving 모델 | `models/best.pt` |
| serving 모델 크기 | 49.61 MB |
| legacy 후보 모델 | 2개 |
| legacy 모델 크기 | `yolov8m.pt` 49.72 MB, `custom.pt` 5.98 MB |
| 탐지 옵션 클래스 | 6개 |
| 신뢰도 임계값 | 0.40 |
| 한 번에 처리하는 등록 사진 | 최대 10장 |
| ai-service 옵션 endpoint | 3개: `/health`, `/options`, `/detect` |
| 백엔드 AI 프록시 endpoint | 1개: `/properties/detect-options` |
| 백엔드 connect timeout | 3초 |
| 백엔드 read timeout | 30초 |
| `/options` warm 평균 | 7.85ms |
| `/detect` 1장 warm 평균 | 379.00ms |
| `/detect` 3장 warm 평균 | 867.46ms |

탐지 클래스:

| 옵션 코드 | 한국어 라벨 | YOLO 클래스명 |
| --------- | ----------- | ------------- |
| `REFRIGERATOR` | 냉장고 | `refrigerator` |
| `MICROWAVE` | 전자레인지 | `microwave` |
| `TV` | TV | `tv` |
| `BED` | 침대 | `bed` |
| `WASHER` | 세탁기 | `washing_machine` |
| `AIR_CONDITIONER` | 에어컨 | `air_conditioner` |

```mermaid
pie showData
    title YOLO 옵션 클래스 구성
    "REFRIGERATOR" : 1
    "MICROWAVE" : 1
    "TV" : 1
    "BED" : 1
    "WASHER" : 1
    "AIR_CONDITIONER" : 1
```

## 3. 발전 흐름

```mermaid
flowchart LR
    A["수동 옵션 체크 - 등록자 직접 선택"] --> B["ai-service 분리 - FastAPI /detect"]
    B --> C["백엔드 프록시 - /properties/detect-options"]
    C --> D["프론트 자동 체크 - 사진 업로드 후 후보 표시"]
    D --> E["DB 저장 - AI_DETECTED + confidence"]
    E --> F["단일 best.pt - 6클래스 통합"]
    F --> G["다중 사진 병합 - 옵션별 최고 신뢰도"]
    G --> H["수동 fallback - AI 실패 시 직접 선택"]
```

| 단계 | 불편했던 지점 | 설계 변화 | 발표용 지표 |
| ---- | ------------- | --------- | ----------- |
| 1. 수동 체크 | 등록자가 옵션을 모두 직접 선택 | 사진 기반 후보 자동 체크 | 6개 옵션 자동 후보 |
| 2. AI 서버 분리 | 백엔드에 모델 로딩을 넣기 부담 | FastAPI `ai-service` 분리 | `/detect` endpoint |
| 3. 백엔드 프록시 | 브라우저가 AI 서버를 직접 호출할 위험 | Spring Boot 내부 프록시 | 인증된 `/properties/detect-options` |
| 4. 프론트 반영 | AI 결과가 저장 흐름과 분리될 위험 | 체크박스 자동 선택 + confidence 표시 | `AI_DETECTED` payload |
| 5. DB 저장 | AI·수동 선택 구분 불가 | `source`, `confidence` 저장 | 재검수 근거 유지 |
| 6. 모델 통합 | COCO/커스텀 모델 분리 운영 복잡 | `best.pt` 단일 6클래스 모델 | serving 모델 1개 |
| 7. 다중 사진 | 사진마다 중복 옵션 발생 | 옵션별 최고 confidence 병합 | 최대 10장 처리 |
| 8. 장애 대응 | AI 실패 시 등록 차단 위험 | 수동 선택 fallback | 업로드 흐름 유지 |

git 이력 기준:

| 날짜 | commit | 들어온 변화 | 설계 관점 해석 |
| ---- | ------ | ----------- | -------------- |
| 2026-06-15 | `525e289` | ai-service 매물 옵션 인식 마이크로서비스 추가 | YOLO 추론 서버가 백엔드와 분리됨 |
| 2026-06-15 | `815eb30` | 매물 옵션 탐지·저장 백엔드 추가 | AI 결과를 `PropertyOption`과 DB 저장 구조에 연결 |
| 2026-06-15 | `2aa4203` | 매물 등록 옵션 자동 인식 UI 추가 | 사진 업로드 후 체크박스 자동 선택 흐름 완성 |
| 2026-06-22 | `462e51a` | `best.pt` 단일 모델 교체 | serving 경로가 단일 6클래스 모델로 정리됨 |

## 4. 무엇이 불편해서 무엇을 썼나

### 4-1. 옵션 수동 입력이 불편해서 사진 기반 후보 탐지를 썼다

매물 등록 화면에서 등록자가 냉장고, 세탁기, 에어컨, 침대 같은 옵션을 직접 체크하면 누락이 생기기 쉽다. 특히 사진에는 이미 옵션 정보가 들어 있는데, 다시 텍스트 체크로 입력하는 것은 반복 작업이다.

그래서 사진 업로드 직후 `/detect`를 호출하고, 감지된 옵션을 체크박스에 자동 반영하도록 했다.

| 비교 항목 | 기존 방식 | 개선 방식 | 줄어든 비용 |
| --------- | --------- | --------- | ----------- |
| 옵션 입력 | 등록자가 직접 체크 | 사진에서 자동 후보 생성 | 반복 체크 감소 |
| 누락 대응 | 사용자가 기억해야 함 | 사진 기반 후보를 먼저 제안 | 누락 가능성 감소 |
| 사용자 검수 | 없음 | 자동 체크 후 수정 가능 | 오탐을 사람이 정정 |

이 설계는 AI가 최종 결정을 대신하는 구조가 아니다. **AI가 후보를 먼저 체크하고, 사용자가 확인 후 수정하는 보조 입력 구조**다.

### 4-2. 백엔드에 모델을 넣기 부담돼서 ai-service를 분리했다

YOLO 모델은 Python 생태계와 `ultralytics`, `PIL`에 의존한다. Spring Boot 백엔드에 직접 올리면 Java 서버의 실행 환경과 모델 의존성이 섞인다.

그래서 FastAPI 기반 `ai-service`를 별도로 두고, 백엔드는 HTTP multipart로 사진만 전달한다.

| 비교 항목 | 기존 가능 방식 | 개선 방식 | 줄어든 비용 |
| --------- | ------------- | --------- | ----------- |
| 모델 실행 위치 | Spring Boot 내부 통합 | FastAPI `ai-service` 분리 | Java 서버 의존성 분리 |
| 모델 로딩 | 요청마다 로딩 위험 | startup 시 1회 로드 후 재사용 | 반복 로딩 제거 |
| 호출 방식 | 브라우저 직접 AI 호출 가능 | 백엔드 내부 프록시 권장 | AI 서버 노출 축소 |
| 장애 응답 | 등록 흐름 전체 실패 위험 | 502 후 수동 선택 안내 | 사용자 등록 흐름 유지 |

발표에서는 "YOLO를 붙였다"보다 **무거운 모델 런타임을 Java 백엔드에서 분리했다**는 점이 중요하다.

### 4-3. 모델이 나뉘어 복잡해서 `best.pt` 단일 모델로 정리했다

초기 문서와 산출물에는 `yolov8m.pt`와 `custom.pt`가 함께 남아 있다. 일반 COCO 사전학습 모델과 커스텀 모델을 나누면 클래스 매핑과 결과 병합이 복잡해진다.

현재 serving 코드는 `YOLO_MODEL` 기본값으로 `models/best.pt`를 사용하고, 이 단일 모델이 6개 클래스를 모두 담당한다.

| 비교 항목 | 기존 후보 | 현재 방식 | 줄어든 비용 |
| --------- | --------- | --------- | ----------- |
| 모델 파일 | `yolov8m.pt` + `custom.pt` 후보 | `best.pt` 단일 serving | 로딩 경로 단순화 |
| 클래스 매핑 | 모델별 매핑 필요 | 6클래스 단일 매핑 | 결과 병합 복잡도 감소 |
| 운영 설명 | 어떤 모델이 serving인지 모호 | `YOLO_MODEL=models/best.pt` | 발표·운영 기준 명확 |

이 단계에서 YOLO 설계는 여러 모델 후보를 들고 가는 구조에서 **serving 모델 1개를 명확히 지정하는 구조**로 바뀌었다.

### 4-4. 사진이 여러 장이라 옵션별 최고 신뢰도 병합을 썼다

등록 사진은 한 장이 아닐 수 있다. 같은 옵션이 여러 사진에서 잡히거나, 어떤 사진에서는 가려져서 안 잡힐 수 있다.

그래서 `detect_images`는 사진별 결과를 단순히 이어붙이지 않고, 옵션 코드별 최고 confidence만 유지한다.

| 비교 항목 | 기존 가능 방식 | 개선 방식 | 줄어든 비용 |
| --------- | ------------- | --------- | ----------- |
| 다중 사진 | 사진별 결과 나열 | 옵션별 최고 confidence 병합 | 중복 옵션 제거 |
| 결과 정렬 | 입력 순서 의존 | confidence 내림차순 | 검수 우선순위 명확 |
| 처리 제한 | 무제한 업로드 위험 | 백엔드에서 최대 10장 | 추론 비용 상한 |

이 구조 덕분에 프론트는 `options` 목록만 보고 체크박스를 켜고, 상세 confidence는 `detections`에서 표시할 수 있다.

### 4-5. AI 결과와 수동 선택을 구분하려고 source와 confidence를 저장했다

AI가 체크한 옵션과 사용자가 직접 체크한 옵션은 운영상 의미가 다르다. 나중에 오탐을 분석하려면 어떤 옵션이 AI에서 왔는지 구분되어야 한다.

그래서 저장 payload는 `optionType`, `source`, `confidence`를 포함하고, DB에는 `AI_DETECTED` 또는 `USER_MANUAL`을 저장한다.

| 비교 항목 | 기존 가능 방식 | 개선 방식 | 줄어든 비용 |
| --------- | ------------- | --------- | ----------- |
| 저장 값 | 옵션 코드만 저장 | `source`, `confidence` 함께 저장 | AI 결과 추적 가능 |
| 수동 수정 | AI와 구분 어려움 | 체크 해제 시 confidence 제거 | 사용자 최종 검수 반영 |
| confidence 범위 | 그대로 저장 위험 | 백엔드에서 0~1 clamp | 비정상 값 방어 |

이 설계는 발표에서 **AI 자동화와 사용자 검수를 동시에 남기는 저장 구조**로 설명하면 된다.

## 5. 가장 중요한 설계 결정 3개

### 5-1. YOLO는 최종 판정자가 아니라 입력 보조자

YOLO 결과는 체크박스를 자동으로 켜는 후보로만 사용한다. 사용자는 결과를 확인하고 수정할 수 있으며, AI가 실패해도 수동 선택으로 등록을 계속할 수 있다.

### 5-2. Python 모델 런타임은 ai-service로 분리

Spring Boot는 인증, 저장, 프록시 역할을 맡고, FastAPI는 모델 추론만 맡는다. 이 분리로 Java 백엔드의 배포 책임과 Python 모델 의존성을 나눴다.

### 5-3. 코드와 DB의 옵션 코드를 1:1로 맞춤

YOLO 클래스명은 내부 모델 이름이고, 서비스 저장 코드는 `PropertyOption` enum이다. `REFRIGERATOR`, `MICROWAVE`, `TV`, `BED`, `WASHER`, `AIR_CONDITIONER`를 프론트·백엔드·DB·ai-service에서 같은 코드로 맞춰 결과 변환 비용을 줄였다.

## 6. 실무형 성능 효과

실측 기준:

- 측정일: 2026-06-23
- 측정 대상: 로컬 AI 서버 `http://localhost:8001`
- 서버 상태: `/health` 기준 `modelsLoaded=true`
- 측정 도구: PowerShell, `curl.exe`
- 반복 기준: `/health`, `/options`는 warm-up 5회 후 30회, `/detect`는 warm-up 2회 후 10회
- 테스트 이미지: 저장소 밖 임시 640x480 JPEG
- 제외 항목: 실제 가전 사진 정답률, 운영 서버 TPS, 동시성 부하테스트, 모델 학습 mAP

응답시간 실측:

| API | 입력 | 반복 | 평균 | P50 | P95 | 해석 |
| --- | ---- | ---: | ---: | --: | --: | ---- |
| `/health` | 없음 | 30회 | 7.83ms | 7.63ms | 8.61ms | 모델 준비 상태 확인은 10ms 이내 |
| `/options` | 없음 | 30회 | 7.85ms | 7.66ms | 8.09ms | 프론트·백엔드 옵션 코드 동기화용 |
| `/detect` | JPEG 1장 | 10회 | 379.00ms | 372.36ms | 406.66ms | 단일 사진 YOLO 추론 경로 |
| `/detect` | JPEG 3장 | 10회 | 867.46ms | 857.30ms | 916.08ms | 사진별 추론 후 옵션 병합 |

최적화별 개선 효과:

| 설계 | 적용 전 위험 | 적용 후 | 수치·효과 |
| ---- | ----------- | ------- | --------- |
| startup 1회 로딩 | 요청마다 모델 로딩 위험 | 프로세스 시작 시 `ApplianceDetector` 생성 | `/detect` 요청은 추론만 수행 |
| 단일 `best.pt` | 모델 2개 후보 병합 필요 | 6클래스 모델 1개 | serving 경로 1개로 축소 |
| 최대 10장 제한 | 업로드 장수만큼 비용 무제한 증가 | 백엔드에서 10장까지만 전달 | 추론 비용 상한 설정 |
| confidence 병합 | 사진별 중복 결과 발생 | 옵션별 최고 confidence 유지 | 체크박스 중복 제거 |
| 수동 fallback | AI 실패 시 등록 막힘 | 실패 메시지 후 직접 선택 | 등록 흐름 유지 |

주의할 점:

| 항목 | 해석 |
| ---- | ---- |
| `/detect` 실측 | 임시 JPEG로 잰 추론 경로 시간이다. 실제 가전 사진 정답률이 아니다. |
| YOLO mAP | 현재 저장소에는 `best.pt`의 학습 mAP metric JSON이 없다. 정답률로 과장하면 안 된다. |
| synthetic 이미지 | blank 성격의 임시 이미지라 탐지 결과의 맞고 틀림은 평가하지 않는다. |
| 운영 성능 | 로컬 warm 상태 실측이다. 운영 서버, GPU/CPU, 동시성에 따라 달라진다. |

발표 포인트:

> "YOLO 성능을 mAP로 과장하지 않고, 실제 서비스에서 줄어든 입력 흐름을 중심으로 설명했습니다. 등록자는 옵션을 6개 직접 기억해 체크하지 않아도 되고, 사진을 올리면 평균 379ms 수준으로 후보가 자동 체크됩니다. AI가 실패해도 수동 선택으로 이어지고, 저장 시 `AI_DETECTED`와 confidence를 남겨 나중에 검수할 수 있습니다."

## 7. 실측 데이터 출처와 실행 과정

### 7-1. 공통 출처

| 항목 | 내용 |
| ---- | ---- |
| ai-service 코드 | `ai-service/app/detector.py`, `ai-service/app/main.py`, `ai-service/app/config.py` |
| 백엔드 코드 | `YoloDetectionClient.java`, `PropertyOptionDetectionService.java`, `PropertyOption.java` |
| 프론트 코드 | `frontend/src/pages/PropertyCreatePage.vue`, `frontend/src/api.js` |
| DB 저장 경로 | `PropertyRepository.java`, `PropertyMapper.xml` |
| 모델 파일 | `ai-service/models/best.pt`, `custom.pt`, `yolov8m.pt` |
| git 이력 | `525e289`, `815eb30`, `2aa4203`, `462e51a` |

### 7-2. 실측 항목 이름

| 이름 | 확인한 것 | 출처 |
| ---- | --------- | ---- |
| `yolo_model_snapshot` | 모델 파일 수와 크기 | `ai-service/models/` |
| `yolo_class_mapping_snapshot` | 6개 옵션 코드와 YOLO 클래스명 | `detector.py`, `PropertyOption.java` |
| `yolo_runtime_snapshot` | threshold, 모델 로딩, endpoint | `config.py`, `main.py` |
| `yolo_backend_flow_snapshot` | 백엔드 프록시, timeout, 최대 파일 수 | `YoloDetectionClient.java`, `PropertyOptionDetectionService.java` |
| `yolo_frontend_flow_snapshot` | 자동 체크와 confidence 표시 | `PropertyCreatePage.vue`, `api.js` |
| `yolo_latency_snapshot` | `/health`, `/options`, `/detect` warm 응답시간 | 로컬 AI 서버 반복 HTTP 요청 |
| `yolo_git_history_snapshot` | 기능 추가와 모델 통합 시점 | `git log`, `git show --shortstat` |

### 7-3. 실행 과정 요약

1. `detector.py`에서 `best.pt` 단일 모델, 6개 클래스 매핑, confidence threshold 적용 방식을 확인했다.
2. `config.py`에서 `YOLO_MODEL` 기본값과 `YOLO_CONF_THRESHOLD=0.40`을 확인했다.
3. `main.py`에서 startup 1회 모델 로딩, `/health`, `/options`, `/detect` endpoint를 확인했다.
4. `YoloDetectionClient.java`에서 백엔드가 multipart로 ai-service를 호출하고, connect/read timeout을 적용하는 것을 확인했다.
5. `PropertyOptionDetectionService.java`에서 빈 파일 제거, 최대 10장 제한, 수동 fallback 흐름을 확인했다.
6. `PropertyCreatePage.vue`에서 탐지 결과가 체크박스를 켜고 confidence를 `AI_DETECTED` payload로 만드는 과정을 확인했다.
7. `PropertyRepository.java`와 `PropertyMapper.xml`에서 `source`, `confidence`가 DB 저장 경로에 포함되는 것을 확인했다.
8. `Get-ChildItem ai-service/models`로 `best.pt`, `custom.pt`, `yolov8m.pt` 크기를 확인했다.
9. `curl.exe`로 로컬 AI 서버 endpoint를 반복 호출해 warm 응답시간을 집계했다.
10. `git log`와 `git show --shortstat`으로 ai-service, 백엔드, 프론트, 단일 모델 통합 커밋을 확인했다.

## 8. 발표 멘트

> "마루의 YOLO 설계는 모델 정확도 하나를 자랑하는 기능이 아니라, 매물 등록자의 반복 입력을 줄이는 설계입니다. 처음에는 사용자가 냉장고, 세탁기, 에어컨 같은 옵션을 직접 체크해야 했지만, 지금은 사진을 올리면 FastAPI ai-service의 `best.pt` 단일 6클래스 모델이 후보 옵션을 뽑고, 프론트가 체크박스를 자동으로 켭니다. 백엔드는 최대 10장만 전달해 추론 비용을 제한하고, 저장할 때 `AI_DETECTED`와 confidence를 남깁니다. 로컬 warm 실측 기준 `/detect` 1장 평균은 379ms이며, AI가 실패해도 수동 선택으로 등록을 계속할 수 있게 설계했습니다."
