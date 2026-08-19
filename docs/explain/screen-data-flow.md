# 펫자리 화면 데이터 흐름

## 1. 보호자 탐색

```text
펫 프로필 화면
  → GET/PUT /api/me/pet-profile
가중치 화면
  → GET/PUT /api/me/pet-fit-weights
지도·점수 검색
  → GET /api/pet-fit-search
매물 상세
  → 매물 + petPolicy
  → GET /api/properties/{id}/pet-fit-score
관심·비교·추천
  → 후보 저장·비교·추천 근거
```

UI는 `petAllowed=null`을 “확인 필요”, `false`를 “반려동물 불가”로 구분한다. 점수가 있어도 정책 충돌을 숨기지 않는다.

## 2. 집주인 등록과 중개사 제안

```text
매물 등록/수정
  → 일반 매물 필드 + petPolicy + 이미지
  → 선택적 6종 가전 AI / 왜곡 검사
제안 가능 목록
  → 중개사 가격·보수·petPolicyVisit·메시지
받은 제안
  → 비교·선택·거절
채팅
  → 반려동물 정책·특약 확인
거래 완료
  → 후기 + petLivingRating / 필요 시 신고
```

이미지 AI는 `petPolicy`를 자동 입력하지 않는다. 현장 미방문 제안은 정책 확인 완료로 표시하지 않는다.

## 3. 운영자

```text
회원 역할 변경(AGENT 부여 포함)
매물 상태·반려 사유·삭제
신고 큐(WRONG_PET_POLICY 포함)
공지사항
펫 적합도·운영 통계
```

운영 API는 서버 역할 검사를 거치며 UI 숨김만으로 권한을 처리하지 않는다.

공개 가입은 `USER`만 가능하고 구조화된 중개사 프로필·검증 화면은 아직 없다. 새 매물은 `ACTIVE`로 저장되므로 위 상태 관리는 등록 전 의무 승인 게이트가 아니라 등록 후 운영 조치다.
