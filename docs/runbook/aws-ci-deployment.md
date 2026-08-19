# AWS CI 배포 설계안 (현재 미활성)

> `aws-deployment.md`의 수동 AWS 배포 절차를 GitLab CI/CD로 옮길 때 검토할 설계안이다. 현재 루트 `.gitlab-ci.yml`은 검증 job만 정의하고 `workflow: never`로 비활성화되어 있으며, AWS 배포 job은 포함하지 않는다. 아래 예시는 실제 AWS 계정·runner에서 실행 검증되지 않았다.

## 1. 목표

이 문서가 제안하는 목표 흐름은 다음과 같다.

```text
GitLab MR
  -> CI 테스트
  -> 백엔드 jar 빌드
  -> Elastic Beanstalk 배포
  -> AI 서버 Docker zip 빌드
  -> AI Elastic Beanstalk 배포
  -> 프론트 dist 빌드
  -> S3 sync
  -> CloudFront invalidation
```

구성이 검증된 뒤의 최종 진입 주소 예시는 다음과 같다.

```text
https://<CLOUDFRONT_DOMAIN>/
```

CloudFront 요청 분기는 수동 배포 문서와 같다.

```text
/                         -> S3 frontend origin
/assets/*                 -> S3 frontend origin
/petjari/*                   -> Spring Boot Elastic Beanstalk origin
/ai/health                -> FastAPI AI Elastic Beanstalk origin
/ai/crawl-news            -> FastAPI AI Elastic Beanstalk origin
/ai/news-price-signal     -> FastAPI AI Elastic Beanstalk origin
```

## 2. CI가 하는 일과 하지 않는 일

설계안의 CI가 하도록 제안하는 일:

- `backend/`를 테스트하고 `petjari-eb.zip`을 만든다.
- `petjari-eb.zip`을 S3 배포 버킷에 올리고 Elastic Beanstalk 백엔드 환경에 배포한다.
- `ai-service/`에 필요한 모델 파일을 S3에서 받아 `petjari-ai-eb.zip`을 만든다.
- `petjari-ai-eb.zip`을 S3 배포 버킷에 올리고 Elastic Beanstalk AI 환경에 배포한다.
- `frontend/`를 빌드하고 `frontend/dist`를 S3 정적 호스팅 버킷에 동기화한다.
- CloudFront invalidation을 생성한다.
- 배포 후 백엔드와 AI health endpoint를 확인한다.

설계안에서도 자동화하지 않는 일:

- RDS 인스턴스 생성
- Elastic Beanstalk application/environment 최초 생성
- CloudFront distribution, origin, behavior 최초 생성
- CloudFront Function 최초 생성
- Kakao Developers 도메인 등록
- Route 53, ACM 인증서 연결

위 항목은 [aws-deployment.md](aws-deployment.md)를 따라 한 번만 준비한다. 반복 배포만 CI로 옮긴다.

## 3. 현재 CI 상태

현재 리포에는 루트 `.gitlab-ci.yml`이 있다. Backend·Frontend·AI 검증 job의 골격은 있지만 아래 규칙 때문에 어떤 pipeline도 실행되지 않는다. AWS package/deploy job도 현재 파일에는 없다.

```yaml
workflow:
  rules:
    - when: never
```

CI 배포를 켜려면 runner·CI 변수·보호 브랜치를 준비하고 현재 검증 job을 실제 runner에서 먼저 통과시킨다. 그 다음 이 문서의 package/deploy 예시를 현재 `.gitlab-ci.yml`과 비교해 필요한 job만 단계적으로 추가하고, 시험 환경에서 검증한 뒤 `workflow: never`를 해제한다. 이 예시를 그대로 덮어쓰지 않는다.

## 4. 선행 인프라

CI 배포 전에 아래 리소스가 있어야 한다.

| 리소스 | 예시 이름 | 용도 |
|---|---|---|
| RDS MySQL | `petjari-mysql` | 단일 `petjari` 운영 DB |
| Backend EB app | `petjari-backend` | Spring Boot 배포 단위 |
| Backend EB env | `petjari-backend-prod` | Spring Boot 실행 환경 |
| AI EB app | `petjari-ai-service` | FastAPI Docker 배포 단위 |
| AI EB env | `petjari-ai-prod` | FastAPI 실행 환경 |
| Frontend S3 bucket | `petjari-frontend-<team>-prod` | Vite 빌드 결과 업로드 |
| EB version S3 bucket | `petjari-eb-versions-<team>-prod` | EB 배포 zip 업로드 |
| AI asset S3 prefix | `s3://<bucket>/ai-service/` | AI 모델 파일 저장 |
| CloudFront distribution | `E123...` | 사용자 진입점 |

AI asset S3 prefix는 아래 구조를 권장한다.

```text
s3://<AI_ASSET_BUCKET>/ai-service/
  models/
    best.pt
    news_direction_lgbm.pkl
    news_impact_lgbm.pkl
    news_direction_catboost.pkl
    news_impact_catboost.pkl
  distortion_detector/
    checkpoints/
      distortion.pt
      meta.json
```

모델 파일은 Git에 커밋하지 않는다. CI가 S3에서 내려받아 AI 배포 zip에 포함한다.

## 5. GitLab CI/CD 변수

GitLab 프로젝트에서 `Settings -> CI/CD -> Variables`에 등록한다.

기본 AWS 변수:

| 변수 | 예시 | 보호 | 마스킹 |
|---|---|---:|---:|
| `AWS_ACCESS_KEY_ID` | `AKIA...` | Yes | Yes |
| `AWS_SECRET_ACCESS_KEY` | `<secret>` | Yes | Yes |
| `AWS_DEFAULT_REGION` | `ap-northeast-2` | Yes | No |

배포 대상 변수:

| 변수 | 예시 |
|---|---|
| `EB_VERSION_BUCKET` | `petjari-eb-versions-team-prod` |
| `BACKEND_EB_APP` | `petjari-backend` |
| `BACKEND_EB_ENV` | `petjari-backend-prod` |
| `AI_EB_APP` | `petjari-ai-service` |
| `AI_EB_ENV` | `petjari-ai-prod` |
| `FRONTEND_BUCKET` | `petjari-frontend-team-prod` |
| `CLOUDFRONT_DISTRIBUTION_ID` | `E1234567890ABC` |
| `CLOUDFRONT_DOMAIN` | `https://dxxxxxxxxxxxxx.cloudfront.net` |

AI asset 변수:

| 변수 | 예시 |
|---|---|
| `AI_MODELS_S3_URI` | `s3://petjari-ai-assets-prod/ai-service/models/` |
| `AI_DISTORTION_CHECKPOINTS_S3_URI` | `s3://petjari-ai-assets-prod/ai-service/distortion_detector/checkpoints/` |

프론트 빌드 변수:

| 변수 | 예시 |
|---|---|
| `VITE_KAKAO_MAP_APP_KEY` | Kakao JavaScript key |

검증 URL 변수:

| 변수 | 예시 |
|---|---|
| `BACKEND_HEALTH_URL` | `https://<domain>/petjari/api/health` |
| `AI_HEALTH_URL` | `https://<domain>/ai/health` |

`AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, API key 값은 문서나 코드에 적지 않는다.

## 6. AWS IAM 권한

CI용 IAM user 또는 role에는 최소한 아래 범위가 필요하다. 실습에서는 `AWSElasticBeanstalkFullAccess`, `AmazonS3FullAccess`, `CloudFrontFullAccess`로 시작할 수 있지만, 운영에서는 아래처럼 좁힌다.

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Sid": "ElasticBeanstalkDeploy",
      "Effect": "Allow",
      "Action": [
        "elasticbeanstalk:CreateApplicationVersion",
        "elasticbeanstalk:UpdateEnvironment",
        "elasticbeanstalk:DescribeApplications",
        "elasticbeanstalk:DescribeApplicationVersions",
        "elasticbeanstalk:DescribeEnvironments",
        "elasticbeanstalk:DescribeEvents"
      ],
      "Resource": "*"
    },
    {
      "Sid": "UploadElasticBeanstalkBundles",
      "Effect": "Allow",
      "Action": [
        "s3:PutObject",
        "s3:GetObject",
        "s3:ListBucket"
      ],
      "Resource": [
        "arn:aws:s3:::<EB_VERSION_BUCKET>",
        "arn:aws:s3:::<EB_VERSION_BUCKET>/*"
      ]
    },
    {
      "Sid": "ReadAiAssets",
      "Effect": "Allow",
      "Action": [
        "s3:GetObject",
        "s3:ListBucket"
      ],
      "Resource": [
        "arn:aws:s3:::<AI_ASSET_BUCKET>",
        "arn:aws:s3:::<AI_ASSET_BUCKET>/*"
      ]
    },
    {
      "Sid": "PublishFrontend",
      "Effect": "Allow",
      "Action": [
        "s3:PutObject",
        "s3:GetObject",
        "s3:DeleteObject",
        "s3:ListBucket"
      ],
      "Resource": [
        "arn:aws:s3:::<FRONTEND_BUCKET>",
        "arn:aws:s3:::<FRONTEND_BUCKET>/*"
      ]
    },
    {
      "Sid": "InvalidateCloudFront",
      "Effect": "Allow",
      "Action": [
        "cloudfront:CreateInvalidation",
        "cloudfront:GetInvalidation"
      ],
      "Resource": "*"
    }
  ]
}
```

`<EB_VERSION_BUCKET>`, `<AI_ASSET_BUCKET>`, `<FRONTEND_BUCKET>`는 실제 버킷명으로 바꾼다.

## 7. 백엔드 EB 환경 변수

백엔드 Elastic Beanstalk 환경에는 아래 값이 미리 들어가 있어야 한다.

```text
SERVER_PORT=5000

PETJARI_BATCH_DB_URL=jdbc:mysql://<RDS_ENDPOINT>:3306/petjari?serverTimezone=Asia/Seoul&characterEncoding=UTF-8&rewriteBatchedStatements=true
PETJARI_BATCH_DB_USERNAME=<DB_USER>
PETJARI_BATCH_DB_PASSWORD=<DB_PASSWORD>
PETJARI_BATCH_INIT_SCHEMA=never

PETJARI_JWT_SECRET=<LONG_RANDOM_SECRET>
PETJARI_JWT_ISSUER=petjari
PETJARI_JWT_ACCESS_TOKEN_TTL_MINUTES=720

PETJARI_AI_SERVICE_BASE_URL=http://<AI_EB_DOMAIN>
PETJARI_AI_SERVICE_DETECT_PATH=/detect
PETJARI_AI_SERVICE_DISTORTION_PATH=/distortion/detect
PETJARI_AI_SERVICE_CONNECT_TIMEOUT_MS=3000
PETJARI_AI_SERVICE_READ_TIMEOUT_MS=30000
PETJARI_AI_SERVICE_ENABLED=true
```

주의:

- `PETJARI_AI_SERVICE_BASE_URL`에는 `/ai`를 붙이지 않는다.
- `/ai`는 브라우저가 CloudFront를 통해 AI 뉴스 기능을 호출할 때만 쓰는 프론트 경로다.
- 백엔드는 AI EB 주소 루트로 `/detect`, `/distortion/detect`를 직접 호출한다.

## 8. AI EB 환경 변수

AI Elastic Beanstalk 환경에는 아래 값을 미리 둔다.

```text
YOLO_MODEL=models/best.pt
YOLO_CONF_THRESHOLD=0.40

NEWS_SENTIMENT_BACKEND=rule
NEWS_EMBEDDING_BACKEND=zero
NEWS_RERANK_BACKEND=keyword

NEWS_DIRECTION_MODEL_PATH=models/news_direction_lgbm.pkl
NEWS_IMPACT_MODEL_PATH=models/news_impact_lgbm.pkl
NEWS_CATBOOST_DIRECTION_MODEL_PATH=models/news_direction_catboost.pkl
NEWS_CATBOOST_IMPACT_MODEL_PATH=models/news_impact_catboost.pkl
NEWS_ENSEMBLE_CATBOOST_WEIGHT=0.50
NEWS_SIGNAL_MAX_ARTICLES=80
```

처음 배포는 `rule`, `zero`, `keyword`로 둔다. Hugging Face 모델 다운로드와 메모리 사용량 때문에 작은 EC2에서 부팅 실패가 날 수 있다. 품질을 올릴 때는 인스턴스 크기를 키운 뒤 `auto` 또는 `hf`로 바꾼다.

## 9. CloudFront 사전 설정

CloudFront에는 origin과 behavior가 이미 있어야 한다.

Origin:

| Origin name | Origin domain |
|---|---|
| `frontend-s3` | frontend S3 bucket |
| `backend-eb` | backend EB domain |
| `ai-eb` | AI EB domain |

AI prefix rewrite function:

```javascript
function handler(event) {
  var request = event.request;

  if (request.uri === '/ai') {
    request.uri = '/';
    return request;
  }

  if (request.uri.startsWith('/ai/')) {
    request.uri = request.uri.substring(3);
  }

  return request;
}
```

AI behavior:

| Path pattern | Origin | Viewer request function |
|---|---|---|
| `/ai/health` | `ai-eb` | `petjari-ai-prefix-rewrite` |
| `/ai/crawl-news` | `ai-eb` | `petjari-ai-prefix-rewrite` |
| `/ai/news-price-signal` | `ai-eb` | `petjari-ai-prefix-rewrite` |

API와 AI behavior는 `CachingDisabled`로 둔다.

## 10. 전체 `.gitlab-ci.yml`

아래 YAML은 현행 파일이 아니라 검토용 참고안이다. 운영 배포 job은 기본 브랜치에서 수동 실행(`when: manual`)되도록 시작한다. 완전 자동 배포로 바꾸기 전에는 승인·rollback·동시 배포 제어를 별도로 검증한다.

```yaml
stages:
  - lint
  - test
  - package
  - deploy
  - verify

variables:
  MAVEN_OPTS: "-Dmaven.repo.local=$CI_PROJECT_DIR/.m2/repository -Dmaven.test.failure.ignore=false"
  NODE_VERSION: "20"
  BACKEND_VERSION_LABEL: "backend-$CI_COMMIT_SHORT_SHA-$CI_PIPELINE_IID"
  AI_VERSION_LABEL: "ai-$CI_COMMIT_SHORT_SHA-$CI_PIPELINE_IID"

.backend-base:
  image: maven:3.9-eclipse-temurin-21
  cache:
    key: "$CI_COMMIT_REF_SLUG-maven"
    paths:
      - .m2/repository/
  before_script:
    - cd backend

.frontend-base:
  image: node:${NODE_VERSION}
  cache:
    key: "$CI_COMMIT_REF_SLUG-npm"
    paths:
      - frontend/node_modules/
  before_script:
    - cd frontend
    - npm ci --prefer-offline --no-audit

.aws-tools:
  image: alpine:3.20
  before_script:
    - apk add --no-cache bash curl jq zip aws-cli
    - aws --version

backend-lint:
  extends: .backend-base
  stage: lint
  script:
    - mvn -B spotless:check
  rules:
    - if: $CI_COMMIT_BRANCH == $CI_DEFAULT_BRANCH
    - changes:
        - backend/**/*
        - .gitlab-ci.yml

backend-test:
  extends: .backend-base
  stage: test
  script:
    - mvn -B test
  artifacts:
    when: always
    reports:
      junit:
        - backend/target/surefire-reports/TEST-*.xml
    expire_in: 1 week
  rules:
    - if: $CI_COMMIT_BRANCH == $CI_DEFAULT_BRANCH
    - changes:
        - backend/**/*
        - .gitlab-ci.yml

backend-package:
  extends: .backend-base
  stage: package
  script:
    - mvn -B package -DskipTests
    - rm -rf deploy
    - mkdir -p deploy
    - cp target/petjari.jar deploy/application.jar
    - printf "web: java -jar application.jar\n" > deploy/Procfile
    - cd deploy
    - zip -r ../petjari-eb.zip .
  artifacts:
    paths:
      - backend/petjari-eb.zip
    expire_in: 1 week
  rules:
    - if: $CI_COMMIT_BRANCH == $CI_DEFAULT_BRANCH
    - changes:
        - backend/**/*
        - .gitlab-ci.yml

frontend-lint:
  extends: .frontend-base
  stage: lint
  script:
    - npm run lint
  rules:
    - if: $CI_COMMIT_BRANCH == $CI_DEFAULT_BRANCH
    - changes:
        - frontend/**/*
        - .gitlab-ci.yml

frontend-test:
  extends: .frontend-base
  stage: test
  script:
    - npm test -- --run
  rules:
    - if: $CI_COMMIT_BRANCH == $CI_DEFAULT_BRANCH
    - changes:
        - frontend/**/*
        - .gitlab-ci.yml

frontend-package:
  extends: .frontend-base
  stage: package
  script:
    - npm run build
  artifacts:
    paths:
      - frontend/dist/
    expire_in: 1 week
  rules:
    - if: $CI_COMMIT_BRANCH == $CI_DEFAULT_BRANCH
    - changes:
        - frontend/**/*
        - .gitlab-ci.yml

commitlint:
  stage: lint
  image: node:${NODE_VERSION}
  before_script:
    - cd frontend
    - npm ci --prefer-offline --no-audit
  script:
    - npx commitlint --from=$CI_MERGE_REQUEST_DIFF_BASE_SHA --to=HEAD --verbose
  rules:
    - if: $CI_PIPELINE_SOURCE == "merge_request_event"

ai-package:
  extends: .aws-tools
  stage: package
  script:
    - cd ai-service
    - rm -rf deploy
    - mkdir -p models distortion_detector/checkpoints deploy
    - aws s3 sync "$AI_MODELS_S3_URI" models/
    - aws s3 sync "$AI_DISTORTION_CHECKPOINTS_S3_URI" distortion_detector/checkpoints/
    - test -f models/best.pt
    - test -f models/news_direction_lgbm.pkl
    - test -f models/news_impact_lgbm.pkl
    - test -f models/news_direction_catboost.pkl
    - test -f models/news_impact_catboost.pkl
    - test -f distortion_detector/checkpoints/distortion.pt
    - test -f distortion_detector/checkpoints/meta.json
    - cp Dockerfile deploy/Dockerfile
    - cp requirements.txt deploy/requirements.txt
    - cp -R app deploy/app
    - cp -R models deploy/models
    - cp -R distortion_detector deploy/distortion_detector
    - find deploy -type d -name __pycache__ -prune -exec rm -rf {} +
    - cd deploy
    - zip -r ../petjari-ai-eb.zip .
  artifacts:
    paths:
      - ai-service/petjari-ai-eb.zip
    expire_in: 1 week
  rules:
    - if: $CI_COMMIT_BRANCH == $CI_DEFAULT_BRANCH
    - changes:
        - ai-service/**/*
        - .gitlab-ci.yml

deploy-backend:
  extends: .aws-tools
  stage: deploy
  needs:
    - job: backend-package
      artifacts: true
  script:
    - test -n "$EB_VERSION_BUCKET"
    - test -n "$BACKEND_EB_APP"
    - test -n "$BACKEND_EB_ENV"
    - S3_KEY="elasticbeanstalk/backend/${BACKEND_VERSION_LABEL}.zip"
    - aws s3 cp backend/petjari-eb.zip "s3://${EB_VERSION_BUCKET}/${S3_KEY}"
    - >
      aws elasticbeanstalk create-application-version
      --application-name "$BACKEND_EB_APP"
      --version-label "$BACKEND_VERSION_LABEL"
      --source-bundle S3Bucket="$EB_VERSION_BUCKET",S3Key="$S3_KEY"
    - >
      aws elasticbeanstalk update-environment
      --environment-name "$BACKEND_EB_ENV"
      --version-label "$BACKEND_VERSION_LABEL"
    - aws elasticbeanstalk wait environment-updated --environment-names "$BACKEND_EB_ENV"
  environment:
    name: production/backend
  rules:
    - if: $CI_COMMIT_BRANCH == $CI_DEFAULT_BRANCH
      when: manual

deploy-ai:
  extends: .aws-tools
  stage: deploy
  needs:
    - job: ai-package
      artifacts: true
  script:
    - test -n "$EB_VERSION_BUCKET"
    - test -n "$AI_EB_APP"
    - test -n "$AI_EB_ENV"
    - S3_KEY="elasticbeanstalk/ai/${AI_VERSION_LABEL}.zip"
    - aws s3 cp ai-service/petjari-ai-eb.zip "s3://${EB_VERSION_BUCKET}/${S3_KEY}"
    - >
      aws elasticbeanstalk create-application-version
      --application-name "$AI_EB_APP"
      --version-label "$AI_VERSION_LABEL"
      --source-bundle S3Bucket="$EB_VERSION_BUCKET",S3Key="$S3_KEY"
    - >
      aws elasticbeanstalk update-environment
      --environment-name "$AI_EB_ENV"
      --version-label "$AI_VERSION_LABEL"
    - aws elasticbeanstalk wait environment-updated --environment-names "$AI_EB_ENV"
  environment:
    name: production/ai
  rules:
    - if: $CI_COMMIT_BRANCH == $CI_DEFAULT_BRANCH
      when: manual

deploy-frontend:
  extends: .aws-tools
  stage: deploy
  needs:
    - job: frontend-package
      artifacts: true
  script:
    - test -n "$FRONTEND_BUCKET"
    - test -n "$CLOUDFRONT_DISTRIBUTION_ID"
    - aws s3 sync frontend/dist "s3://${FRONTEND_BUCKET}" --delete
    - >
      aws cloudfront create-invalidation
      --distribution-id "$CLOUDFRONT_DISTRIBUTION_ID"
      --paths "/*"
  environment:
    name: production/frontend
  rules:
    - if: $CI_COMMIT_BRANCH == $CI_DEFAULT_BRANCH
      when: manual

verify-production:
  extends: .aws-tools
  stage: verify
  needs:
    - deploy-backend
    - deploy-ai
    - deploy-frontend
  script:
    - test -n "$BACKEND_HEALTH_URL"
    - test -n "$AI_HEALTH_URL"
    - curl -fsS "$BACKEND_HEALTH_URL"
    - curl -fsS "$AI_HEALTH_URL"
    - |
      if [ -n "$CLOUDFRONT_DOMAIN" ]; then
        curl -fsS "$CLOUDFRONT_DOMAIN/" > /tmp/petjari-index.html
      fi
  rules:
    - if: $CI_COMMIT_BRANCH == $CI_DEFAULT_BRANCH
      when: manual
```

## 11. Job 실행 순서

처음 운영 배포는 수동 job을 아래 순서로 실행한다.

1. `deploy-ai`
2. AI EB 환경의 `/health` 확인
3. 백엔드 EB 환경 변수 `PETJARI_AI_SERVICE_BASE_URL`이 AI EB 주소인지 확인
4. `deploy-backend`
5. `deploy-frontend`
6. `verify-production`

AI 주소가 바뀌지 않는 한 3번은 반복할 필요가 없다.

## 12. AI 모델 배포 방식

AI 모델 파일은 CI가 S3에서 내려받는다. 모델을 갱신할 때는 먼저 S3 asset prefix를 갱신한다.

```powershell
aws s3 sync ai-service/models s3://<AI_ASSET_BUCKET>/ai-service/models/ --delete
aws s3 sync ai-service/distortion_detector/checkpoints s3://<AI_ASSET_BUCKET>/ai-service/distortion_detector/checkpoints/ --delete
```

그 다음 GitLab CI에서 `ai-package`와 `deploy-ai`를 실행한다.

검증 기준:

```powershell
Invoke-WebRequest "https://<CLOUDFRONT_DOMAIN>/ai/health"
```

정상 응답에는 아래 값이 포함되어야 한다.

```json
{
  "status": "ok",
  "modelsLoaded": true,
  "distortionReady": true,
  "newsSignalLoaded": true,
  "newsCrawlerLoaded": true
}
```

`modelsLoaded=false`이면 `AI_MODELS_S3_URI`나 `YOLO_MODEL` 경로를 확인한다. `distortionReady=false`이면 `AI_DISTORTION_CHECKPOINTS_S3_URI`와 `distortion_detector/checkpoints` 파일을 확인한다.

## 13. 백엔드 배포 검증

CI가 백엔드를 배포한 뒤 아래를 확인한다.

```powershell
Invoke-WebRequest "https://<CLOUDFRONT_DOMAIN>/petjari/api/health"
Invoke-WebRequest "https://<CLOUDFRONT_DOMAIN>/petjari/api/regions"
```

매물 사진 AI 기능은 백엔드가 AI EB로 직접 호출한다. CloudFront의 `/ai` 경로를 거치지 않는다.

```text
Spring Boot backend
  -> PETJARI_AI_SERVICE_BASE_URL
  -> http://<AI_EB_DOMAIN>/detect
  -> http://<AI_EB_DOMAIN>/distortion/detect
```

프론트에서 매물 등록 화면을 열고 사진 업로드 후 옵션 자동 체크 또는 수동 fallback이 동작하는지 확인한다.

## 14. 프론트 배포 검증

CI가 프론트를 배포한 뒤 아래를 확인한다.

```powershell
Invoke-WebRequest "https://<CLOUDFRONT_DOMAIN>/"
Invoke-WebRequest "https://<CLOUDFRONT_DOMAIN>/map"
Invoke-WebRequest "https://<CLOUDFRONT_DOMAIN>/login"
```

`/map`이나 `/login` 직접 접속이 403/404이면 CloudFront default behavior에 `petjari-spa-rewrite` Function이 연결되어 있는지 확인한다.

## 15. Rollback

Elastic Beanstalk는 이전 application version으로 되돌릴 수 있다.

백엔드 rollback:

```powershell
aws elasticbeanstalk update-environment `
  --environment-name <BACKEND_EB_ENV> `
  --version-label <PREVIOUS_BACKEND_VERSION_LABEL>
```

AI rollback:

```powershell
aws elasticbeanstalk update-environment `
  --environment-name <AI_EB_ENV> `
  --version-label <PREVIOUS_AI_VERSION_LABEL>
```

프론트 rollback은 S3에 이전 `dist`를 다시 sync하고 CloudFront invalidation을 생성한다. 프론트 산출물을 장기 보관하려면 CI에서 `frontend/dist`를 별도 S3 prefix에 버전별로 저장하는 job을 추가한다.

## 16. 자주 나는 오류

| 증상 | 원인 | 해결 |
|---|---|---|
| Pipeline이 아예 안 뜸 | `.gitlab-ci.yml`에 `workflow: when: never`가 남아 있음 | 비활성 workflow 제거 |
| Job이 pending | GitLab Runner 미등록 | project runner 등록 |
| `target/petjari.jar` 없음 | Maven `finalName` 또는 package 실패 | `backend/pom.xml`과 package 로그 확인 |
| EB backend 502 | `SERVER_PORT=5000` 누락 또는 DB 연결 실패 | 백엔드 EB 환경 변수와 로그 확인 |
| AI EB 502 | Docker 컨테이너 부팅 실패 | EB logs, `Dockerfile`, `EXPOSE 8001`, `/health` 확인 |
| `modelsLoaded=false` | `models/best.pt` 누락 | `AI_MODELS_S3_URI`와 S3 asset 확인 |
| `distortionReady=false` | checkpoint 누락 | `AI_DISTORTION_CHECKPOINTS_S3_URI` 확인 |
| `/ai/news-price-signal` 404 | `/ai` prefix가 그대로 AI 서버로 전달됨 | `petjari-ai-prefix-rewrite` 연결 |
| `/petjari/api/...` 403/404 | CloudFront `/petjari/*` behavior 누락 | backend origin behavior 추가 |
| 로그인 유지 안 됨 | CloudFront가 쿠키를 백엔드로 전달하지 않음 | `/petjari/*` behavior의 origin request policy 확인 |
| 프론트 변경 반영 안 됨 | CloudFront 캐시 | invalidation 생성 확인 |

## 17. 보안 원칙

- `.env`, `.env.local`을 CI artifact나 배포 zip에 넣지 않는다.
- AWS access key는 GitLab CI/CD Variables에 `Protected`, `Masked`로 둔다.
- 운영 배포 job은 기본 브랜치에서만 실행한다.
- 운영 배포 job은 처음에는 `manual`로 둔다.
- AI `/detect`, `/distortion/detect`는 CloudFront에 직접 열지 않는다.
- RDS inbound는 `0.0.0.0/0:3306`으로 열지 않는다.
- S3 frontend bucket은 CloudFront OAC로만 접근하게 둔다.
- 모델 파일은 Git에 커밋하지 않고 S3 asset bucket에서 관리한다.

## 18. 최종 체크리스트

- [ ] GitLab Runner가 등록되어 있다.
- [ ] `.gitlab-ci.yml`의 `workflow: when: never`가 제거되어 있다.
- [ ] AWS CI/CD Variables가 등록되어 있다.
- [ ] `EB_VERSION_BUCKET`에 CI가 zip을 업로드할 수 있다.
- [ ] `AI_MODELS_S3_URI`에 필수 모델 파일이 있다.
- [ ] `AI_DISTORTION_CHECKPOINTS_S3_URI`에 `distortion.pt`, `meta.json`이 있다.
- [ ] `deploy-ai` 후 `https://<domain>/ai/health`가 200을 반환한다.
- [ ] 백엔드 EB의 `PETJARI_AI_SERVICE_BASE_URL`이 AI EB domain을 가리킨다.
- [ ] `deploy-backend` 후 `https://<domain>/petjari/api/health`가 200을 반환한다.
- [ ] `deploy-frontend` 후 `/`, `/map`, `/login`이 열린다.
- [ ] CloudFront `/ai/...` behavior는 cache disabled다.
- [ ] CloudFront `/petjari/*` behavior는 cache disabled다.

## 19. 관련 문서

- [AWS 수동 배포 가이드](aws-deployment.md)
- [GitLab 보호 설정](gitlab-protection.md)
- [명령줄 실행 가이드](command-line.md)
- [AI 서버 README](../../ai-service/README.md)
