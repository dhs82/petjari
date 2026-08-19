> [!WARNING]
> 역사자료: 펫자리 리팩터링 이전 기준선입니다. 현재 제품·API·DB 계약으로 사용하지 마세요.

# 상권 분석 RAG 동작 흐름

> `/nearby-facilities`의 상권 분석 채팅이 질문을 받아 DB를 조회하고 LLM 답변과 후보 카드로 표시되는 흐름을 설명한다.

## 1. 한 줄 요약

상권 분석 채팅은 LLM이 DB에 직접 접속하지 않는다. 백엔드가 질문에서 지역과 업종을 추출하고, MySQL의 상가·인구·시설 데이터를 실시간 집계한 뒤, 그 결과를 LLM 프롬프트의 근거 자료로 넣는다.

현재 방식은 벡터 임베딩 기반 RAG가 아니라 **SQL 기반 실시간 RAG**다.

```text
사용자 질문
  → 프론트 채팅 API 호출
  → 백엔드 의도 추출
  → DB 실시간 집계
  → 행정동별 기회점수 계산
  → LLM 프롬프트에 DB 근거 주입
  → 답변 + 구조화된 후보 카드 반환
```

## 2. 예시 질문

```text
서울 강남구에서 카페를 열기 좋은 동을 수요와 경쟁 기준으로 비교해줘
```

이 질문이 들어오면 시스템은 다음 조건을 추출한다.

| 추출 항목 | 값 |
|---|---|
| 시도 | `서울특별시` |
| 시군구 | `강남구` |
| 업종 | `카페` |
| 카페 검색 키워드 | `카페`, `커피` |
| 관련 업종 키워드 | `카페`, `커피`, `디저트` |

`서울`처럼 축약된 시도명은 `서울특별시`로 정규화한다.

## 3. 프론트 요청 흐름

사용자가 질문을 입력하거나 빠른 질문을 누르면 [useAiChat.js](../../frontend/src/composables/useAiChat.js)가 채팅 API를 호출한다.

```js
await apiFetch('/nearby-facilities/chat', {
  method: 'POST',
  body: JSON.stringify({ message: content, history }),
});
```

요청 본문은 핵심적으로 다음 형태다.

```json
{
  "message": "서울 강남구에서 카페를 열기 좋은 동을 수요와 경쟁 기준으로 비교해줘",
  "history": []
}
```

응답은 일반 답변 텍스트와 구조화된 분석 결과를 함께 받는다.

```json
{
  "answer": "강남구에서는 ...",
  "model": "gpt-5.4-mini",
  "analysis": {
    "sido": "서울특별시",
    "sigungu": "강남구",
    "businessType": "카페",
    "districts": []
  }
}
```

## 4. 백엔드 의도 추출

[CommercialAnalysisService.java](../../backend/src/main/java/org/example/maru/service/CommercialAnalysisService.java)가 질문에서 상권 분석에 필요한 조건을 뽑는다.

1. `message`에서 시도명을 찾는다.
2. 시도 별칭을 정규화한다.
3. 정규식으로 `강남구`, `유성구`, `해운대구` 같은 시군구를 찾는다.
4. 업종 프로필에서 `카페`, `약국`, `베이커리`, `편의점` 같은 지원 업종을 찾는다.

현재 지원하는 주요 업종 프로필은 다음과 같다.

| 업종 | 대표 키워드 | 관련 키워드 |
|---|---|---|
| 떡볶이 | `떡볶`, `분식` | `분식`, `김밥`, `떡볶` |
| 분식 | `분식`, `김밥`, `떡볶` | `분식`, `김밥`, `떡볶` |
| 카페 | `카페`, `커피` | `카페`, `커피`, `디저트` |
| 치킨 | `치킨`, `닭강정` | `치킨`, `닭강정` |
| 편의점 | `편의점`, `CU`, `GS25`, `세븐일레븐` | `편의점` |
| 약국 | `약국` | `약국` |
| 베이커리 | `빵`, `베이커리`, `제과` | `베이커리`, `제과` |
| 식당 | `한식`, `음식`, `식당` | `음식`, `한식` |

지역 또는 업종이 부족하면 DB 조회를 하지 않고 기존 일반 채팅 흐름으로 둔다.

## 5. DB 실시간 조회

[CommercialAnalysisRepository.java](../../backend/src/main/java/org/example/maru/repository/CommercialAnalysisRepository.java)는 요청 시점에 MySQL을 조회한다.

상가 데이터는 `commercial_stores`에서 행정동별로 집계한다.

```sql
SELECT admin_dong_name AS dong_name,
       COUNT(*) AS total_stores,
       SUM(CASE WHEN cat_large = '음식' THEN 1 ELSE 0 END) AS food_stores,
       SUM(CASE WHEN (카페/커피 조건) THEN 1 ELSE 0 END) AS target_stores,
       SUM(CASE WHEN (카페/커피/디저트 조건) THEN 1 ELSE 0 END) AS related_stores
  FROM commercial_stores
 WHERE sido_name = :sido
   AND sigungu_name = :sigungu
 GROUP BY admin_dong_name
```

인구 데이터는 `region_population`의 최신 `base_ym` 기준으로 가져온다.

| 값 | 의미 |
|---|---|
| `total` | 전체 인구 |
| `age_10_19` + `age_20_29` + `age_30_39` | 현재 상권 수요층으로 쓰는 10~30대 |
| `elderly_65_plus` | 고령 인구 |

주변 시설 데이터는 `facilities`에서 주소 문자열에 시군구와 행정동명이 포함되는 시설을 센다.

| 시설 타입 | 쓰임 |
|---|---|
| `SCHOOL` | 학생·학부모 수요와 생활권 근거 |
| `HOSPITAL` | 의료 접근성·약국 후보지 근거 |
| `CONVENIENCE` | 생활편의 시설 밀도 근거 |
| `DISABLED_FACILITY` | 마루 도메인의 접근성 맥락 보조 근거 |

## 6. 행정동별 점수 계산

백엔드는 행정동마다 `opportunityScore`를 계산한다.

| 요소 | 가중치 | 계산 방향 |
|---|---:|---|
| 수요층 | 35% | 10~30대 인구가 많을수록 높음 |
| 상권 활성도 | 25% | 음식점 수가 많을수록 높음 |
| 낮은 경쟁 | 25% | 같은 업종 점포 수가 적을수록 높음 |
| 주변 시설 | 15% | 학교·병원·편의시설·장애인시설이 많을수록 높음 |

예를 들어 카페 질문에서는 `targetStores`가 카페/커피 관련 경쟁 점포 수다. 같은 지역 안에서 경쟁 점포 수가 적은 행정동일수록 경쟁 점수가 높아진다.

최종 점수는 0~100 사이 값으로 정규화하고, 상위 5개 행정동을 후보로 반환한다.

## 7. LLM 프롬프트 주입

[NearbyFacilityChatService.java](../../backend/src/main/java/org/example/maru/service/NearbyFacilityChatService.java)는 기본 시스템 프롬프트 뒤에 DB 분석 컨텍스트를 추가한다.

컨텍스트는 이런 형태다.

```text
DB-backed commercial district analysis for MARU.
Use only this retrieved data as evidence.
Do not invent rent, revenue, foot traffic, or barrier-free status.

Region: 서울특별시 강남구
Business type: 카페

Ranked district candidates:
1. 역삼동 / score=... / foodStores=... / targetStores=... / targetPopulation=...
Reasons: ...
Cautions: ...
```

LLM의 역할은 DB를 조회하는 것이 아니라, 백엔드가 만든 숫자와 근거를 바탕으로 사람이 읽기 쉬운 답변을 만드는 것이다.

## 8. 화면 표시

[NearbyFacilitiesPage.vue](../../frontend/src/pages/NearbyFacilitiesPage.vue)는 LLM 답변 아래에 `analysis.districts`를 카드로 표시한다.

카드에 표시하는 값은 다음과 같다.

| 화면 항목 | 응답 필드 |
|---|---|
| 동 이름 | `district.dongName` |
| 기회점수 | `district.opportunityScore` |
| 경쟁 점포 | `district.targetStores` |
| 음식점 | `district.foodStores` |
| 수요층 | `district.targetPopulation` |
| 시설 | `schoolCount + hospitalCount + convenienceCount + disabledFacilityCount` |
| 근거 | `district.reasons` |

따라서 사용자는 LLM의 문장형 답변과 백엔드가 계산한 숫자 카드를 같이 본다.

## 9. 데이터가 없을 때

`commercial_stores`에 해당 `sido_name`과 `sigungu_name` 데이터가 없으면 후보 동 목록을 만들 수 없다.

이 경우 백엔드는 빈 `districts`와 데이터 없음 안내를 반환한다. 프론트는 후보 카드 없이 LLM 답변만 보여준다.

데이터가 일부만 있을 때도 주의가 필요하다.

- `region_population`이 없으면 수요층이 0으로 계산된다.
- `facilities` 주소와 행정동명이 잘 맞지 않으면 시설 수가 적게 잡힌다.
- 임대료, 실제 매출, 유동인구, 무장애 여부는 현재 DB에 없으므로 답변에서 확정하지 않는다.

## 10. 현재 한계와 확장 방향

현재 점수 가중치는 질문 문구에 따라 바뀌지 않는다. 예를 들어 “수요와 경쟁 기준으로 비교해줘”라고 물어도 계산식은 고정 가중치를 쓴다. 다만 LLM 답변은 수요와 경쟁을 더 강조하도록 정리할 수 있다.

향후 확장할 때는 다음 순서가 적절하다.

1. 질문에서 “수요 중심”, “경쟁 적은 곳”, “고령층 중심” 같은 분석 모드를 추출한다.
2. 분석 모드별로 점수 가중치를 다르게 적용한다.
3. 임대료·매출·유동인구 데이터가 생기면 별도 테이블로 추가하고 점수 요소에 반영한다.
4. 행정동 주소 매칭 대신 좌표 기반 반경 집계를 도입해 시설 수 정확도를 높인다.
