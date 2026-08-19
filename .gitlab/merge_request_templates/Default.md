## 무엇을 했나
<!-- 변경의 핵심을 2~5개 불릿으로. PR 제목과 일치하게. -->
-

## 왜
<!-- 사용자/시스템 관점의 이유. FR/LFR ID가 있으면 인용. -->
-

## 어떻게 검증했나
- [ ] 로컬에서 동작 확인 (`mvn spring-boot:run` / `npm run dev`)
- [ ] 단위 테스트 통과 (`mvn test` / `npm test -- --run`)
- [ ] 빌드 통과 (`mvn package` / `npm run build`)
- [ ] 컨벤션 준수 (`docs/conventions/`)
- [ ] (UI 변경 시) **웹 접근성** 확인 — ARIA · 키보드 · 색 대비 · 대체 텍스트
- [ ] (펫 정책/점수 변경 시) `null`과 `false`, category key, 프론트·API·DB 계약 확인
- [ ] (AI 설명 변경 시) 6종 가전·왜곡 검사 범위를 넘는 과장 없음
- [ ] (정본 문서 영향 시) 관련 `docs/` 갱신

## 영향 범위
<!-- 해당하는 것에 X -->
- [ ] backend
- [ ] frontend
- [ ] DB 스키마
- [ ] CI/툴링
- [ ] 문서

## 스크린샷 / 로그
<!-- UI 변경 시 Before / After 캡처. 에러 메시지·실행 로그가 있으면 첨부. -->

## 관련
<!-- - Refs FR-xxx, LFR-xxx
     - Closes #이슈번호 -->
-

---

/label ~feature
