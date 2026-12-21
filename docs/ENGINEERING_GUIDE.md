# Naisa Engineering Guide

이 문서는 나이사의 공통 개발 규칙을 관리하는 단일 기준 문서다. `AGENTS.md`들은 읽기 순서만 안내하며 규칙을 복제하지 않는다.

## 1. 근거와 적용 상태

- **Notion 원문**: FE/BE 개발 규칙, Git/Github 규칙을 보존한다. 코드 컨벤션은 안내 문구만 있고 개발 환경의 FE/BE 하위 페이지는 비어 있다.
- **현재 적용 결정**: Vue 3 + FSD, Java 21 + Spring Boot의 도메인 기반 계층형 구조, Node 24.15.0/JDK 21, `scripts/` 공통 검증 경로를 사용한다.
- **참고 구조**: MAIRRY의 지침 읽기 순서, 공통 규칙의 단일 관리, 로컬·CI 명령 재사용 방식만 참고했다. 업무 코드와 기술 스택은 가져오지 않았다.

## 2. 작업 시작 순서

1. `git status --short`로 다른 작업자의 변경을 확인하고 덮어쓰지 않는다.
2. [01_PRD.md](01_PRD.md)와 [02_MVP_SCOPE.md](02_MVP_SCOPE.md)에서 MVP·확장 범위를 확인한다.
3. 이 문서와 담당 디렉터리의 `AGENTS.md`를 읽는다.
4. 화면 변경이면 [04_SCREEN_SPEC.md](04_SCREEN_SPEC.md)와 [03_USER_FLOW.md](03_USER_FLOW.md), API 변경이면 [07_API_SPEC.md](07_API_SPEC.md), 데이터 변경이면 [06_ERD.md](06_ERD.md)를 먼저 확인한다.
5. 작은 단위로 구현하고 `scripts/`의 담당 영역 검증을 실행한다.
6. 계약·동작·폴더 구조가 달라졌으면 관련 문서를 같은 변경에서 갱신한다.

문서와 구현이 충돌하면 코드를 기준으로 조용히 진행하지 않는다. 원문, 적용 결정, 확인 필요 사항을 구분해 문서를 먼저 또는 함께 고친다.

## 3. 공통 규칙

- 한 파일은 한 가지 책임을 갖고, 공개 경계에는 명시적인 타입을 둔다.
- 비밀값·개인정보·토큰을 코드, 문서, 테스트 픽스처와 로그에 남기지 않는다. `.env.local`, `application-secret.yml`은 커밋하지 않는다.
- 관련 없는 파일을 함께 포맷하거나 수정하지 않는다.
- 상태 문자열과 단위는 한 곳에서 관리한다. 치수는 `가로 × 깊이 × 높이`와 mm, 시간은 API 계약이 정해지기 전까지 문서의 UTC/KST 구분을 유지한다.
- 실패·빈 상태·로딩·성공을 모두 다룬다. 실패 시 사용자의 입력과 미저장 작업을 가능한 한 보존한다.
- 브랜치·커밋·리뷰 규칙은 [12_GIT_CONVENTION.md](12_GIT_CONVENTION.md)를 따른다.
- 커밋 작성자·커미터는 저장소에 설정된 사용자 Git 계정을 사용한다. 커밋과 PR에 AI 도구의 `Co-Authored-By` 공동 작성자나 `Generated with` 서명을 추가하지 않는다.

## 4. Frontend: Vue 3 + FSD

의존 방향은 `app → pages → widgets → features → entities → shared`다.

- 상위 레이어만 하위 레이어를 사용한다.
- 같은 레이어의 서로 다른 슬라이스를 직접 결합하지 않는다. 여러 feature의 조합은 widget 또는 page가 담당한다.
- 다른 슬라이스는 `index.ts` 공개 진입점으로만 사용한다.
- 슬라이스 내부에는 실제 책임이 생길 때만 `ui/`, `model/`, `api/`, `lib/`를 만든다.
- `pages`는 라우트 화면 조합, `widgets`는 독립적인 큰 UI 블록, `features`는 사용자 동작, `entities`는 업무 개념, `shared`는 업무 규칙 없는 공통 코드다.
- 서버 호출은 slice의 `api/`에서 `shared/api`를 사용한다. 화면이 HTTP 세부 형식을 직접 다루지 않는다.
- Vue 컴포넌트는 PascalCase, 슬라이스 폴더는 kebab-case, 함수·변수는 camelCase를 사용한다.
- TypeScript strict 설정을 유지하고 `any`를 공개 경계에 두지 않는다.
- 디자인 토큰·상태·전환 조건은 디자인 가이드와 사용자 흐름을 따른다.

아직 구현하지 않은 슬라이스를 빈 폴더로 만들지 않는다.

### 디자인 시스템(`@naisa/ui`)

- 토큰·서체·공통 클래스·공통 컴포넌트는 `frontend/packages/ui`에서만 관리한다. 업무 개념(워크스페이스·가구)은 넣지 않는다.
- 색·모서리·그림자는 `src/styles/tokens.css`의 토큰만 쓴다. Tailwind 기본 색상은 꺼져 있으므로 새 색이 필요하면 토큰을 먼저 추가한다.
- 반복되는 모양은 준비된 클래스로 쓴다. 예: `btn btn-md btn-evergreen-primary`, `text-black-h1`, `card-white-base`, `input-white-base`.
- 동작이나 상태가 있는 요소는 `UiButton`, `UiModal`, `UiTextField` 같은 컴포넌트를 쓴다.
- 공통 컴포넌트를 추가·변경하면 같은 폴더의 `*.stories.ts`에 상태와 동작을 함께 적는다. 스토리는 테스트로 실행되며 접근성 위반도 실패로 처리한다.
- 장식용 3D 이미지는 `frontend/tools/assets`의 모델을 고치고 `pnpm assets`로 다시 만든다.

## 5. Backend: 도메인 기반 계층형

업무 기능은 `com.naisa.domain.<domain>` 아래에서 역할별로 나눈다.

```text
controller/       HTTP 요청·검증·응답 DTO
service/          유스케이스, 트랜잭션, 도메인 간 조율
domain/           업무 모델과 불변 규칙
repository/       해당 도메인의 조회·저장 계약과 구현
integration/      AI, S3, OAuth 등 외부 연동이 생길 때만
```

- 호출 흐름은 `controller → service → domain/repository`다.
- Controller는 `@Valid`와 변환만 담당하고 Repository를 직접 호출하지 않는다.
- 요청·응답 DTO는 Controller 경계에 두며 Entity를 그대로 반환하지 않는다.
- 트랜잭션 경계는 Service에 둔다. 조회는 가능한 경우 `readOnly = true`를 사용한다.
- 다른 도메인의 Repository를 직접 호출하지 않고 그 도메인의 공개 Service를 사용한다.
- AI 상담은 배치 조회 Service를 통해 읽고, 배치 검증·변경·저장은 layout 도메인이 담당한다.
- 순환 의존이 생기면 상위 유스케이스 조정자를 두거나 경계를 다시 나눈다.
- URL은 `/api` + 복수형 명사 + 소문자 하이픈을 기본으로 한다. 실제 경로는 API 명세가 확정된 뒤 그 계약을 우선한다.
- JPA, MySQL, JWT, S3, GPT, AWS는 Notion 아키텍처에 적힌 후보/결정이다. 인증·AI 세부 계약이 확정되기 전 실제 도메인 코드를 선행하지 않는다.

## 6. API·데이터 변경 절차

API 명세 원문은 현재 비어 있으므로 실제 API를 만들기 전에 [07_API_SPEC.md](07_API_SPEC.md)의 확인 항목을 합의해야 한다.

1. API 명세에 메서드, 경로, 인증, 요청·응답 필드, 상태 코드와 오류 예시를 기록한다.
2. Backend DTO·Service·구현을 변경한다.
3. Frontend 타입·호출 코드를 같은 계약에 맞춘다.
4. Backend API 테스트와 Frontend 상태 처리를 갱신한다.
5. 스키마 변경이면 [06_ERD.md](06_ERD.md), 마이그레이션과 저장소 테스트를 함께 갱신한다.

## 7. 검증 명령

저장소 루트에서 실행한다. 로컬과 CI 모두 같은 스크립트를 사용한다.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-frontend.ps1  # pnpm install --frozen-lockfile, lint, typecheck, test, build, Storybook build
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-backend.ps1   # Gradle Wrapper clean test build
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify.ps1           # 두 영역 전체
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-docker.ps1    # Docker 이미지·MySQL 연동·HTTP 검증
```

- 기준 런타임: Node.js 24.15.0, pnpm 10.34.7(`pnpm-lock.yaml`), JDK 21.
- 스크립트는 PATH에서 pnpm 실행 파일을 찾고, Windows는 `gradlew.bat`, Linux/macOS는 `./gradlew`를 고른다.
- Docker 검증은 Frontend 이미지 안에서 lint/typecheck/build, Backend 이미지 안에서 test/bootJar를 실행하고 MySQL 연동 기동까지 확인한다.
- 사용법은 [scripts/README.md](../scripts/README.md), CI 정의는 `.github/workflows/ci.yml`에 있다.

## 8. 완료 조건

- 담당 영역의 lint/typecheck/test/build가 통과한다.
- 정상·빈 상태·오류·권한 거부·재시도 흐름을 변경 범위에 맞게 검증한다.
- 공개 API나 스키마가 바뀌면 명세, 양쪽 구현, 테스트를 함께 변경한다.
- 화면이 바뀌면 전환 조건과 디자인 가이드를 확인하고 PR에 캡처를 남긴다.
- 실행하지 못한 검증은 통과로 표시하지 않고 사유와 재현 명령을 PR에 기록한다.
- 문서 링크와 실행 명령이 실제 경로를 가리킨다.
