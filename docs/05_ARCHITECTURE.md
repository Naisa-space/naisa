# 시스템 아키텍처

## 1. Notion 원문

시스템 아키텍처 페이지에서 직접 확인한 텍스트는 `DB 접근 JPA`, `인증 JWT`, `자체 견적 시스템`, `파일 저장 AWS S3`, `AI 모델 GPT`, `서버 인프라 AWS`다. 첨부 인포그래픽의 세부 화살표·구성은 공개 데이터에서 이미지 파일 자체를 해석하지 못했으므로 [원문](https://quaint-talk-6c5.notion.site/4232205acd8880969e29d0c55117b13f) 확인이 필요하다.

기획서의 기술안에는 Vue.js+TresJS, Spring Boot, MySQL/PostgreSQL, S3, LLM/MCP가 있고 Kafka·Redis·Vision AI 일부는 취소선이다. 인프라는 OCI ARM64+Docker Compose로 적혀 시스템 아키텍처의 AWS와 충돌한다.

## 2. 이번에 적용한 결정

| 영역 | 적용 | 상태 |
| --- | --- | --- |
| Frontend | Vue 3, TypeScript, Vite, Vue Router, Pinia, Axios, Three.js | 초기 기동 가능 |
| Frontend 구조 | Feature-Sliced Design | 실제 필요한 경로만 생성 |
| 디자인 시스템 | Tailwind CSS 4, pnpm workspace `@naisa/ui`, Storybook | 토큰·클래스·공통 컴포넌트 적용 |
| Backend | Java 21, Spring Boot 4.2, Gradle Wrapper | 초기 기동 가능 |
| Backend 구조 | 도메인 우선 + 도메인 내부 계층 | 업무 기능 착수 때 생성 |
| DB | MyBatis 4.0, MySQL 로컬, H2 테스트 | 회원 테이블 SQL 초기화 적용 |
| API 문서 | springdoc OpenAPI | 업무 API 계약은 비어 있음 |
| 외부 연동 | OAuth2/S3/GPT 후보 | 실제 연동 미구현 |
| CI | Node 24.15.0, JDK 21, 공통 PowerShell 검증 | PR/main 적용 |

카카오 OAuth2 로그인 뒤 나이사 JWT를 발급한다. Access Token은 FE 메모리에만 두고 정확히 3분간
사용하며, Refresh Token은 HttpOnly·SameSite=Lax 쿠키와 서버의 해시 저장소로 관리한다. 갱신할 때
Refresh Token을 회전하고 이전 토큰을 즉시 폐기한다. OAuth2 인가 요청 중에만 Spring Security 세션을
사용하고 로그인 성공 직후 세션을 폐기한다. 배포는 AWS EC2 한 대로 정했다(7절). GPT 모델·안전 정책은 문서 충돌/상세 부재로 확정하지 않았다.
회원 저장 계층은 팀 요청에 따라 Notion 원문의 JPA에서 MyBatis로 변경했다. 현재 `app_user`와
`oauth_identity`만 SQL 매퍼를 사용하며, 로컬 MySQL과 H2 테스트용 초기 스키마를 분리한다.

## 3. 저장소 구조

```text
naisa/
├─ AGENTS.md
├─ CLAUDE.md
├─ compose.yaml
├─ frontend/
│  ├─ AGENTS.md
│  ├─ Dockerfile
│  ├─ .storybook/
│  ├─ packages/ui/   # @naisa/ui 디자인 시스템
│  ├─ tools/assets/  # 장식용 3D 이미지 생성
│  └─ src/
├─ backend/
│  ├─ AGENTS.md
│  ├─ Dockerfile
│  ├─ gradlew / gradlew.bat
│  └─ src/
├─ docs/
│  └─ ENGINEERING_GUIDE.md
├─ scripts/
│  ├─ verify.ps1
│  ├─ verify-frontend.ps1
│  ├─ verify-backend.ps1
│  └─ verify-docker.ps1
└─ .github/
   ├─ workflows/ci.yml
   └─ pull_request_template.md
```

MAIRRY에서는 루트/FE/BE의 짧은 AGENTS 진입점, 공통 가이드 단일 기준, `scripts/` 명령을 CI가 재사용하는 하네스 구조만 참고했다. Claude Code는 루트 `CLAUDE.md`에서 같은 기준 문서로 진입한다.

### Docker 실행 경계

- `frontend` 이미지는 Node 24에서 lint·타입 검사·Vite 빌드를 수행하고 Nginx로 정적 파일과 `/api` 프록시를 제공한다.
- `backend` 이미지는 JDK 21에서 테스트와 bootJar를 수행하고 JRE 21에서 실행한다.
- `db`는 MySQL 8.4와 UTF-8 설정을 사용하며 Backend는 DB 헬스체크 통과 후 기동한다.
- 루트 `compose.yaml`은 세 서비스를 통합하고, `backend/compose.yaml`은 Backend 단독 개발을 위한 DB 전용 구성으로 유지한다.

## 4. Frontend FSD

### 의존 방향

```text
app → pages → widgets → features → entities → shared
```

- 상위 레이어만 아래 레이어에 의존한다.
- 같은 레이어의 서로 다른 슬라이스는 직접 결합하지 않는다.
- 다른 슬라이스는 `index.ts` 공개 진입점으로만 사용한다.
- feature 간 연결은 page 또는 widget에서 조합한다.
- slice 내부 segment(`ui/model/api/lib`)는 실제 책임이 있을 때만 만든다.

### 실제 구조

```text
frontend/src/
├─ app/
│  ├─ App.vue
│  ├─ main.ts
│  ├─ router/index.ts
│  └─ styles/main.css
├─ pages/
│  ├─ home/{index.ts,ui/HomePage.vue}
│  ├─ login/{index.ts,ui/LoginPage.vue}
│  ├─ mypage/{index.ts,ui/MyPage.vue}
│  ├─ work-spaces/     # 저장한 워크스페이스 목록
│  └─ workspace/       # 작업 화면
├─ widgets/
│  ├─ app-header/
│  ├─ workspace-header/
│  ├─ workspace-panel/    # 왼쪽 메뉴와 오른쪽 패널
│  ├─ workspace-preview/  # 홈의 다섯 방향 + 대각선 프리뷰
│  └─ layout-canvas/      # 2D·3D 편집 캔버스
├─ features/
│  └─ edit-layout/     # 방·가구 편집, 실행 취소, 자동 저장
├─ entities/
│  └─ workspace/       # 타입, 배치 계산, 저장소, 3D 장면
└─ shared/
   ├─ api/{client.ts,index.ts}
   ├─ config/index.ts
   └─ ui/
```

- `@naisa/ui`는 모든 레이어에서 쓸 수 있는 외부 패키지로 취급하며 `src`를 참조하지 않는다.
- 2D·3D·프리뷰·썸네일은 같은 mm 단위 워크스페이스 데이터를 읽는다.
- 이 브라우저에만 있는 워크스페이스는 `entities/workspace/api/workspaceRepository`가 `localStorage`에, 평면도 이미지와 버전 기록은 `floorPlanImages`와 `versionRepository`가 IndexedDB에 저장한다. 서버로 옮긴 워크스페이스는 배치를 `workspaceSocket`, 버전 기록을 `versionApi`, 평면도 이미지를 `floorPlanImageApi`로 서버에 저장한다. 받은 평면도 이미지는 IndexedDB에도 사본을 둔다.

아직 쓰지 않는 경로는 생성하지 않았다. 기능 착수 시 후보는 다음과 같다.

```text
features/upload-floorplan/
features/send-ai-message/
shared/lib/
```

MIBT는 [통합 명세](14_MIBT_SPEC.md)의 계약에 따라 `features/mibt`, `domain.mibt` 경계를 사용한다.

## 5. Backend 도메인 기반 계층형

### 패키지 경계

```text
com.naisa.domain.<domain>/
├─ controller/       # HTTP와 DTO
├─ service/          # 유스케이스·트랜잭션·조율
├─ domain/           # 모델·규칙
├─ repository/       # 조회·저장
└─ integration/      # AI·S3 등 필요할 때
```

- `controller → service → domain/repository` 방향을 지킨다.
- 다른 도메인의 Repository를 직접 호출하지 않고 공개 Service를 호출한다.
- AI 상담은 배치 조회 Service를 사용한다. 충돌·권한·저장 규칙은 layout 도메인이 책임진다.
- DTO는 Controller 경계에 두고 Service/Domain을 HTTP에 종속시키지 않는다.
- 도메인 간 순환이 생기면 상위 유스케이스 조정자나 이벤트 경계로 해소한다.

### 실제 초기 구조

```text
backend/src/main/java/com/naisa/
├─ NaisaApplication.java
└─ global/
   ├─ config/
   ├─ entity/
   ├─ exception/
   └─ response/
```

업무 코드가 없으므로 빈 도메인 패키지는 만들지 않았다. Notion 용어와 현재 범위를 기준으로 향후 후보는 `user`, `project/workspace`, `floorplan`, `furniture`, `layout`, `chat/ai`다. `moving`, `quote`, `disposal`은 현재 확장 범위다.

## 6. 데이터 흐름

```text
Vue page/widget
  → feature/entity API
  → shared HTTP client
  → Spring controller/DTO
  → domain service
  → domain/repository
  → MySQL

공동 편집
  화면의 편집 → 내 화면에 바로 반영 → WebSocket
  → workspace handler(프로젝트별 한 줄로 처리)
  → workspace service(권한 확인, 순번 부여, 저장)
  → MySQL
  → 같은 워크스페이스를 연 모두에게 같은 순서로 전달

AI feature
  → AI domain service
  → layout public query service
  → Responses API integration
  → 읽기 전용 Tool loop
  → SSE 답변·완료·오류

풍수 지식 검색(#150)
  → search_knowledge Tool
  → knowledge service(처음 한 번: Markdown을 ## 단위로 나눔 → DB에 없는 조각만 임베딩 → 메모리 색인)
  → 질문 임베딩 → 코사인 유사도 상위 4개
  → 임베딩 실패 시 5분간 두 글자 묶음 키워드 검색으로 대체
  → 본문은 모델에, 문서 제목·출처는 SSE sources로 화면에

Floorplan upload
  → floorplan service
  → file integration(S3 후보)
  → file metadata/저장소(방식 미정)
```

남이사 AI는 `chat` 도메인이 대화와 메시지, 호출량, 모델 호출 조율을 맡는다. 프로젝트·워크스페이스·MIBT
도메인은 인증 사용자와 프로젝트 범위가 확정된 읽기 전용 조회만 제공한다. 모델이 보낸 사용자 ID나 프로젝트 ID는
사용하지 않는다. 호출 흐름은 `질문 → 프로젝트 접근 확인 → 대화 소유권 확인 → 이전 메시지 조회 → 등록 Tool만
실행 → SSE 전송 → 완료 메시지 저장`이며, 중단·오류 답변은 완료 메시지로 저장하지 않는다. Tool은 데이터를
바꾸지 않고 가구 배치 추천도 상담 문장만 반환한다. 실제 엔드포인트와 이벤트 계약은 [API 명세](07_API_SPEC.md)에 있다.

공동 편집의 접속자 목록과 전달 순서는 backend 메모리에 있다. 그래서 **backend는 한 대로 실행한다.** 두 대로 나누면 다른 서버에 연결한 사람의 편집이 다시 연결할 때까지 보이지 않는다.

## 7. 운영 배포

화면은 Vercel, API는 AWS EC2 한 대로 나눈다. EC2에는 `compose.yaml`과 `compose.prod.yaml`을 겹쳐 db·backend·caddy만 띄우고, Caddy가 HTTPS를 맡는다. 화면과 API가 다른 사이트라 인증·CSRF 쿠키는 `SameSite=None; Secure`로 보낸다. main CI가 통과하면 GitHub Actions가 EC2에 SSH로 들어가 다시 배포한다. 절차는 [운영 배포](17_DEPLOYMENT.md)에 있다. 기획서의 OCI 안은 쓰지 않는다.

## 8. 결정 대기

- Refresh Token 유효 시간과 다중 기기 세션 종료 정책은 운영 정책으로 추가 확정한다.
- AI 기능 목록, 모델, 평가·안전·비용·대화 보존.
- backend를 여러 대로 늘릴 때 서버 사이에 편집과 접속자를 전달할 방법.
- MySQL 확정 여부와 운영 스키마 마이그레이션 도구. 현재 회원 테이블은 시작 시 `CREATE TABLE IF NOT EXISTS`로 초기화한다.
