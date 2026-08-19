# runbook/

> 펫자리를 실행, 빌드, 배포, 운영하는 절차를 모아둔다.

## 담는 것

- IntelliJ 실행 설정
- CLI/PowerShell 실행 절차
- AWS 배포 절차
- 외부 데이터 수집 배치 실행과 검증
- GitLab 운영 보호 설정

## 담지 않는 것

- 기술 스택 설명: [`../architecture/tech-stack.md`](../architecture/tech-stack.md)
- 코드 스타일 규칙: [`../conventions/code-backend.md`](../conventions/code-backend.md), [`../conventions/code-frontend.md`](../conventions/code-frontend.md)
- DB 스키마 정본: [`../architecture/erd-mysql.md`](../architecture/erd-mysql.md), [`../database/`](../database/)

## 파일

| 파일 | 내용 |
|---|---|
| `onboarding.md` | **★ 팀 인수인계 — 클론→DB(Flyway 자동)→덤프→실행까지 한 문서. 새 팀원은 여기부터.** |
| `intellij.md` | IntelliJ Run Configuration |
| `command-line.md` | CMD/PowerShell 실행 방법 |
| `aws-deployment.md` | 실행 검증 전 수동 AWS 참고안. RDS, Elastic Beanstalk, S3/CloudFront 구성 후보 |
| `aws-ci-deployment.md` | 현재 미활성인 CI 배포 설계안. 현행 `.gitlab-ci.yml`에는 AWS deploy job이 없음 |
| `external-data-batch.md` | 외부 데이터 수집 배치(`HOSPITAL_SYNC`) 실행, 테스트, 실제 MySQL/API 검증 |
| `news-price-model-training.md` | 뉴스 가격 예측 모델용 가격 CSV 생성, 뉴스 크롤링, 학습 데이터 생성, LightGBM·CatBoost 학습 절차 |
| `gitlab-protection.md` | GitLab 보호 브랜치, push rule, MR/CI 보호 설정 |
