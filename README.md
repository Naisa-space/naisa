# 🏠 나이사 (NAISA)

평면도와 가구 배치를 중심으로 이사 준비를 돕는 서비스입니다. AI 챗봇과 기타 AI 기능을 MVP에 포함하고, 이삿짐·부피 계산·처분·견적 기능은 확장 범위로 관리합니다.

**🔗 서비스 바로가기: <https://naisa-psi.vercel.app>**

| 구분 | 주소 |
| --- | --- |
| 웹사이트 | <https://naisa-psi.vercel.app> |
| API 서버 | <https://naisa-app.duckdns.org> |
| GitHub | <https://github.com/Naisa-space/naisa> |
| GitLab (SSAFY) | <https://lab.ssafy.com/s16/a11/project/finalproject/6> |

![나이사 첫 화면](docs/assets/readme/intro.png)

## 주요 화면

| 가구 배치 (3D) | 평면도 (2D) |
| --- | --- |
| ![3D로 가구를 배치하고 겹침을 알려 주는 워크스페이스](docs/assets/workspace/workspace-3d.webp) | ![방 크기와 문 위치를 그린 2D 평면도](docs/assets/workspace/floor-plan-2d.webp) |
| 방 크기와 가구 치수로 3D 배치를 미리 보고, 겹치는 가구를 바로 알려 줍니다. | 방 크기·문·창 위치를 2D로 그려 새집 구조를 만듭니다. |

| 실시간 협업 | MIBT 인테리어 취향 검사 |
| --- | --- |
| ![여러 명이 함께 편집하는 워크스페이스와 벽지·가구 추가 패널](docs/assets/workspace/workspace-collaboration.webp) | ![사진을 골라 답하는 MIBT 검사 문항](docs/assets/mibt/live-living-room.png) |
| 가족·동거인을 초대해 같은 배치를 함께 고치고 페이지·버전을 관리합니다. | 사진을 골라 답하면 12가지 인테리어 취향 유형 중 나에게 맞는 유형을 찾아 줍니다. |

<details>
<summary>MIBT 결과 화면 보기</summary>

![MIBT 결과: 추천 스타일·소재·색상과 유형별 일치도](docs/assets/mibt/result-desktop.png)

</details>

## 프로젝트 구조

```text
naisa/
├─ CLAUDE.md  # Claude Code 문서 진입점
├─ compose.yaml # Frontend · Backend · MySQL 통합 실행
├─ frontend/   # Vue 3 · TypeScript · Vite · Feature-Sliced Design
├─ backend/    # Java 21 · Spring Boot · 도메인 기반 계층형
├─ docs/       # 제품·도메인·아키텍처·협업 문서
├─ scripts/    # 로컬·CI 공통 검증 명령
└─ .github/    # CI·이슈·PR 템플릿
```

## 실행 환경

- Node.js `^22.22.2` 또는 `>=24.15.0`
- pnpm 10(프론트엔드 잠금 파일은 `pnpm-lock.yaml`)
  - Node.js 24 이하: `corepack enable pnpm`을 실행하면 `package.json`의 `packageManager`에 적힌 버전을 씁니다.
  - Node.js 25 이상은 corepack이 기본으로 들어 있지 않습니다. `npm install -g pnpm@10.34.7`로 같은 버전을 설치합니다.
- JDK 21
- 로컬 백엔드 실행 시 MySQL 8
- 통합 컨테이너 실행 시 Docker Desktop 또는 Docker Engine + Compose

## 프론트엔드

Windows PowerShell에서는 실행 정책의 영향을 피하도록 `pnpm.cmd`를 사용할 수 있습니다.
PATH에 pnpm shim이 없지만 Corepack이 설치되어 있으면 아래 명령의 `pnpm.cmd`를
`corepack pnpm`으로 바꿔 실행할 수 있습니다.

```powershell
Set-Location frontend
Copy-Item .env.example .env.local -ErrorAction SilentlyContinue
pnpm.cmd install
pnpm.cmd dev
```

- 개발 서버: <http://localhost:5173>
- 프로덕션 빌드: `pnpm.cmd build`
- 린트: `pnpm.cmd lint`
- 변경 없는 린트 검사: `pnpm.cmd lint:check`
- 공통 컴포넌트 확인: `pnpm.cmd storybook` (<http://localhost:6006>)
- 단위·Storybook 테스트: `pnpm.cmd test` (Chrome 필요)
- 패키지 추가: `pnpm.cmd add 패키지명`, 개발용은 `pnpm.cmd add -D 패키지명`. `@naisa/ui`에 넣을 때는 `pnpm.cmd add --filter @naisa/ui 패키지명`을 씁니다.

`npm install`은 쓰지 않습니다. pnpm 전용인 `workspace:*` 연결을 npm이 읽지 못해 설치가 실패합니다. 예전에 npm으로 설치한 `node_modules`가 있으면 `pnpm install`이 새 구조로 바꿉니다.

인트로는 `/`, 카카오 로그인은 `/login`, 로그인 완료 확인은 `/auth/callback`, 보호된 내 정보·보관함은 `/mypage`에서 확인합니다. 개발 서버는 `/api`와 `/oauth2` 요청을 로컬 백엔드 `http://localhost:8080`으로 전달합니다. 브라우저에서는 `http://localhost:5173`으로 접속하세요. 카카오 앱의 Redirect URI와 백엔드 `FRONTEND_BASE_URL`은 아래 설정과 일치해야 합니다. 배포 시에는 FE의 `VITE_BACKEND_BASE_URL`을 동일 출처 또는 사용 중인 백엔드 공개 주소에 맞춥니다.

macOS/Linux 셸에서는 같은 명령의 `pnpm.cmd`를 `pnpm`으로 바꾸면 됩니다.

## 백엔드

로컬 MySQL 접속 정보는 환경 변수로 설정합니다. 아래 값은 개발용 예시이며 실제 비밀값을 커밋하지 않습니다.

```powershell
Set-Location backend
$env:DB_URL = 'jdbc:mysql://localhost:3306/naisa?serverTimezone=Asia/Seoul&characterEncoding=UTF-8&allowPublicKeyRetrieval=true&useSSL=false'
$env:DB_USERNAME = 'naisa'
$env:DB_PASSWORD = 'naisa'
$env:KAKAO_LOGIN_KEY = '카카오 REST API 키'
$env:KAKAO_CLIENT_SECRET = '카카오 Client Secret'
$env:KAKAO_REDIRECT_URI = 'http://localhost:8080/login/oauth2/code/kakao'
$env:FRONTEND_BASE_URL = 'http://localhost:5173'
.\gradlew.bat bootRun
```

- API: <http://localhost:8080>
- Swagger UI: <http://localhost:8080/swagger-ui.html>
- 전체 빌드·테스트: `.\gradlew.bat build`
- DB 없이 기동 확인: `.\gradlew.bat bootRun --args="--spring.profiles.active=test"`

회원 데이터는 MyBatis로 저장하고, MySQL 스키마는 Flyway가
`backend/src/main/resources/db/migration`의 버전 순서로 자동 반영합니다. 기존 비어 있지 않은 DB는
버전 1을 기준점으로 등록한 뒤 이후 마이그레이션을 적용하며, 테스트에서는 H2용 SQL을 사용합니다.
기존 JPA로 생성된 MySQL 테이블을 전환할 때는 먼저 백업하고 컬럼·유일 제약·`subject` 정렬 규칙을
확인하세요.

기존 회원 DB는 애플리케이션 시작 시 `V2__signup_completion.sql`이 자동 적용됩니다. 기존 회원은 가입 완료로
이관되고, 이후 카카오로 처음 로그인한 회원은 표시 이름을
확인하는 `/signup/complete` 화면에서 가입을 마쳐야 `/mypage` 등 서비스 API를 이용할 수 있습니다.
카카오 동의항목은 `profile_nickname`과 `account_email`만 활성화·요청합니다. 두 값 중 하나라도
제공되지 않으면 로그인을 완료하지 않습니다. 이메일로 계정을 합치지 않습니다.

카카오디벨로퍼스 앱에서 카카오 로그인을 활성화하고, REST API 키의 Redirect URI에
`http://localhost:8080/login/oauth2/code/kakao`를 등록합니다. `KAKAO_LOGIN_KEY`는 JavaScript 키가
아닌 **REST API 키**이며, REST API 키의 Client Secret이 활성화된 앱은 `KAKAO_CLIENT_SECRET`도
반드시 설정해야 합니다. 로그인 시작 경로는
`http://localhost:8080/oauth2/authorization/kakao`입니다. 로컬 기본값으로 서버는 기동할 수 있지만
실제 키를 설정하지 않으면 카카오 로그인은 동작하지 않습니다.

macOS/Linux에서는 `./gradlew`를 사용합니다.

## Docker 통합 실행

저장소 루트의 `compose.yaml`은 Frontend, Backend, MySQL을 함께 빌드하고 실행합니다. 기본 포트는 각각 `5173`, `8080`, `3306`입니다.

```powershell
docker compose up --build --detach --wait
Invoke-WebRequest -UseBasicParsing http://localhost:5173/
Invoke-WebRequest -UseBasicParsing http://localhost:8080/v3/api-docs
Invoke-WebRequest -UseBasicParsing http://localhost:8080/swagger-ui.html
docker compose down
```

필요하면 루트 `.env.example`을 `.env`로 복사해 `FRONTEND_PORT`, `BACKEND_PORT`, `DB_PORT`, `DB_USERNAME`, `DB_PASSWORD`, `DB_ROOT_PASSWORD` 기본값을 바꿀 수 있습니다. `.env`는 커밋하지 않습니다. 개발 DB 데이터는 `mysql-data` 볼륨에 유지됩니다. 로컬 HTTP는 `AUTH_COOKIE_SECURE=false`, HTTPS 운영 환경은 `AUTH_COOKIE_SECURE=true`를 사용합니다.

## 공통 검증

로컬과 CI는 같은 스크립트를 사용합니다. 저장소 루트에서 실행합니다.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-frontend.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-backend.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-docker.ps1
```

- 프론트엔드: `pnpm install --frozen-lockfile` → lint → 타입 검사 → 프로덕션 빌드
- 백엔드: Gradle Wrapper `clean test build`
- Docker: 두 이미지 내부 빌드·테스트 → MySQL 연동 기동 → Frontend/OpenAPI/Swagger UI HTTP 200 확인
- 자세한 사용법: [scripts/README.md](scripts/README.md)

## MVP 브라우저 E2E

카카오와 LLM의 실제 키를 쓰지 않고도 실제 JWT·Refresh Token·CSRF·SSE·WebSocket 계약을 통과하는
테스트 프로필 흐름을 실행할 수 있습니다. Chrome이 필요하며 터미널 세 개를 사용합니다.

```powershell
# 터미널 1
Set-Location backend
.\gradlew.bat bootTestRun --args="--spring.profiles.active=test --naisa.frontend-base-url=http://localhost:4173 --spring.sql.init.data-locations=classpath:collaboration-users.sql --naisa.test-ai.enabled=true --naisa.ai.api-key=test-key"

# 터미널 2
Set-Location frontend
corepack pnpm dev --host 127.0.0.1 --port 4173

# 터미널 3
Set-Location frontend
node tools/e2e/mvp.mjs http://127.0.0.1:4173 http://127.0.0.1:8080
node tools/e2e/moving.mjs http://127.0.0.1:4173 http://127.0.0.1:8080   # 12단계 이삿짐 목록 흐름
node tools/measure/collaboration.mjs http://127.0.0.1:4173 http://127.0.0.1:8080 20
```

13단계 이사업체 흐름(`tools/e2e/partner.mjs`)은 관리자 회원이 필요합니다. 아래 SQL을 파일로 저장하고 터미널 1의
`--spring.sql.init.data-locations`에 `,file:<경로>`로 더한 뒤 `node tools/e2e/partner.mjs http://127.0.0.1:4173 http://127.0.0.1:8080 1 3`을 실행합니다.
14단계 관리자 화면 흐름은 같은 준비로 `node tools/e2e/admin.mjs http://127.0.0.1:4173 http://127.0.0.1:8080 1 3`을 실행합니다.
15단계 견적 요청 흐름은 `node tools/e2e/quote.mjs http://127.0.0.1:4173 http://127.0.0.1:8080`으로 확인합니다(주소 검색 팝업은 막고 직접 입력 경로를 확인).
16단계 업체 견적 흐름은 `--spring.sql.init.data-locations`에 `,file:../frontend/tools/e2e/fixtures/quote-partners.sql`을 더한 뒤
`node tools/e2e/offer.mjs http://127.0.0.1:4173 http://127.0.0.1:8080`으로 확인합니다.
18단계 업체 매칭 흐름(비교 → 선택 → 수락 → 현장 정보 → 진행·완료 → 이력, 거절·취소·동시 처리)은 같은 준비로 `node tools/e2e/match.mjs http://127.0.0.1:4173 http://127.0.0.1:8080`을 실행합니다.
20단계 리뷰 흐름(이사 완료 → 리뷰·평점 → 프로필·견적 반영 → 업체 답변 → 수정·삭제 → 재집계)은 같은 준비로 `node tools/e2e/review.mjs http://127.0.0.1:4173 http://127.0.0.1:8080`을 실행합니다.
21단계 관리자 운영 흐름(견적·매칭 현황 → 신고 처리 → 리뷰 숨김 → 공개 화면·평점 → 운영 통계)은 같은 준비에 아래 관리자 회원 SQL을 더해 `node tools/e2e/admin-operation.mjs http://127.0.0.1:4173 http://127.0.0.1:8080 3`을 실행합니다.
22단계 전체 흐름(업체 신청·승인 → 이삿짐 → 요청 → 견적 → 비교·선택 → 수락 → 배치도 → 완료 → 리뷰 → 관리자 현황·신고)은 관리자 회원 SQL까지 더한 같은 준비로 `node tools/e2e/moving-service.mjs http://127.0.0.1:4173 http://127.0.0.1:8080`을 실행합니다. 회원 13이 업체로 바뀌므로 다시 돌릴 때는 backend를 새로 켭니다.
17단계 견적 비교 흐름(요청 게시 → 두 업체 제출 → 수정 → 비교 → 관심 → 철회)은 같은 준비로 `node tools/e2e/compare.mjs http://127.0.0.1:4173 http://127.0.0.1:8080`을 실행합니다.
19단계 알림 흐름(요청 게시 → 업체 알림 → 견적·선택·수락 알림 → 상세 이동 → 읽음 → 재접속)은 같은 준비로 `node tools/e2e/notification.mjs http://127.0.0.1:4173 http://127.0.0.1:8080`을 실행합니다.

```sql
INSERT INTO app_user (id, email, display_name, signup_completed, mibt_onboarding_status, role, created_at)
VALUES (3, 'admin@example.com', '운영자', TRUE, 'SKIPPED', 'ADMIN', CURRENT_TIMESTAMP);
```

첫 명령의 `/test/**` 경로와 AI 대역은 `backend/src/test`에만 있어 운영 산출물에는 포함되지 않습니다.
E2E는 프로젝트·워크스페이스·배치 저장·외부 모바일 공유와 MIBT·남이사 SSE·대화 재조회를 검증합니다.
실제 카카오·GMS 연동은 `.env`에 키를 설정한 별도 테스트 환경에서 확인해야 합니다.

주요 API 성능 기준은 같은 테스트 서버를 켠 뒤 다음 명령으로 재현합니다.

```powershell
Set-Location frontend
node tools/measure/api.mjs http://127.0.0.1:8080 100 50 10
```

## 배포 상태

- Frontend: Vercel이 `main` 브랜치를 자동 배포합니다. → <https://naisa-psi.vercel.app>
- Backend·MySQL: `main` CI가 통과하면 GitHub Actions Deploy 워크플로가 GHCR 이미지를 만들어 AWS EC2에 배포합니다. → <https://naisa-app.duckdns.org>
- 배포 절차와 운영 설정은 [운영 배포(AWS EC2)](docs/17_DEPLOYMENT.md), 방문자 통계와 부하 테스트는 [서비스 지표](docs/18_SERVICE_METRICS.md)를 참고합니다.

## 문서

- [문서 안내와 조사 범위](docs/README.md)
- [프로젝트 제안](docs/00_PROJECT_PROPOSAL.md)
- [PRD](docs/01_PRD.md)
- [MVP 범위·기능 명세](docs/02_MVP_SCOPE.md)
- [사용자 흐름](docs/03_USER_FLOW.md)
- [화면·디자인 명세](docs/04_SCREEN_SPEC.md)
- [아키텍처](docs/05_ARCHITECTURE.md)
- [ERD·테이블 명세](docs/06_ERD.md)
- [API 명세 상태](docs/07_API_SPEC.md)
- [초기 검증 시나리오](docs/09_TEST_SCENARIO.md)
- [구현 계획](docs/10_IMPLEMENTATION_PLAN.md)
- [팀 역할](docs/11_TEAM_OWNERSHIP.md)
- [Phase 0 도메인·기술 결정](docs/13_PHASE0_DECISIONS.md)
- [운영 배포(AWS EC2)](docs/17_DEPLOYMENT.md)
- [서비스 지표·부하 테스트](docs/18_SERVICE_METRICS.md)
- [공통 개발 가이드](docs/ENGINEERING_GUIDE.md)
- [Git·GitHub 협업 규칙](docs/12_GIT_CONVENTION.md)

# 시연 계정 로그인

기존 카카오 로그인과 함께 사용할 수 있다. 기본값은 비활성이다. `local` 또는 `demo` 프로필과
`DEMO_LOGIN_ENABLED=true`를 함께 설정해야 API와 로그인 폼이 활성화되고 네 계정이 초기화된다.
다른 프로필에서는 플래그가 켜져도 시연 로그인과 초기화가 등록되지 않는다.

저장소 루트에서 PowerShell로 실행한다(기존 `.env`의 JWT·DB 설정 사용).

```powershell
docker compose -f compose.yaml -f compose.demo.yaml up -d --build
```

시연 모드를 다시 기동할 때도 두 Compose 파일을 함께 지정한다. `compose.demo.yaml`이 로그인 활성 값을
명시하므로 터미널 환경변수나 Git에서 제외된 `.env` 수정 없이 같은 설정을 재현할 수 있다.
기본 `compose.yaml`만 사용하는 실행은 기존 `DEMO_LOGIN_ENABLED` 설정을 따르며 기본값은 `false`다.

`http://localhost:5173/login`의 **아이디·비밀번호 로그인 폼**을 사용한다.
아이디와 계정별 임시 비밀번호는 Git에서 제외한 `.local/demo-credentials.properties`에 생성된다.
컨테이너 안에서는 `/app/demo/demo-credentials.properties`이며 프론트엔드에 전달하지 않는다.
파일을 시연자에게 로컬에서 제공하고 공개 저장소·화면·로그에는 복사하지 않는다.

| 아이디 | 역할 | 용도 |
| --- | --- | --- |
| `demo-user` | `USER` | 이삿짐 등록, 견적 요청, 업체 비교·선택 |
| `demo-partner-a` | `PARTNER` | 승인 업체 A 견적 제출·매칭 수락 |
| `demo-partner-b` | `PARTNER` | 승인 업체 B 비교 견적 제출 |
| `demo-admin` | `ADMIN` | 업체 승인·운영 화면 |

두 업체는 서울·경기 지역의 가정 이사(`HOME`)를 제공한다. 해당 조건으로 일반 회원의 요청을
게시하면 두 업체가 같은 요청을 조회한다. 시연 프로젝트와 견적 요청은 화면에서 만든다.
재시작은 기존 계정·비밀번호·업체 상태를 유지한다. 파일을 잃어버리거나 DB 해시와 다르면
비밀번호를 바꾸지 않고 기동을 중단하므로 파일을 복원해야 한다.

Backend를 직접 실행하면 `backend/`에서 아래 명령을 사용한다. 자격증명 경로의 기본값은
`../.local/demo-credentials.properties`이며 `DEMO_CREDENTIALS_FILE`로 변경할 수 있다.

```powershell
$env:SPRING_PROFILES_ACTIVE = 'local'
$env:DEMO_LOGIN_ENABLED = 'true'
./gradlew.bat bootRun
```

시연 로그인 API와 폼을 끄려면 아래와 같이 Backend를 다시 만든다.

```powershell
$env:DEMO_LOGIN_ENABLED = 'false'
docker compose up -d backend
```

이 설정은 신규 시연 로그인을 닫는다. 이미 발급된 JWT·Refresh Token은 기존 만료·로그아웃 정책을 따른다.
