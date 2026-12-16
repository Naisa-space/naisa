# MVP 통합 테스트 및 안정화 (#68)

측정일: 2026-12-16(KST). 기준 커밋은 `origin/main`의 `0e7782c`다.

## 결론

- BE `clean test build`, FE lint·typecheck·620개 테스트·build·Storybook build가 기준선에서 통과했다.
- 브라우저 E2E가 JWT 전환과 MIBT 온보딩 추가 뒤 실행되지 않던 결함을 재현했다. 테스트 로그인이 Refresh Token을 발급하고 테스트 사용자가 온보딩을 건너뛴 상태가 되도록 고쳐 다시 실행했다.
- Refresh Token 갱신과 로그아웃이 같은 세션에서 동시에 실행되면 로그아웃 뒤 활성 자손 토큰이 남을 수 있는 경쟁 조건을 재현했다. 세션 행 잠금으로 두 작업을 직렬화하고 해당 동시성 테스트를 5회 반복해 통과했다.
- 프로젝트 생성 → 워크스페이스 → 예시 가구 배치 저장 → 버전 → 공유 → 비회원 모바일 3D·현장 가이드와, MIBT 10문항 → 남이사 SSE → 새로고침 후 대화 재조회가 한 브라우저 시나리오로 통과했다.
- 100개 프로젝트의 목록·상세·워크스페이스 초기 조회와 2·10·30개 협업 연결을 측정했다. 새 N+1, 중복 이벤트, 상태 불일치가 관찰되지 않아 제품 성능 코드는 바꾸지 않았다.

## 환경과 대역

| 항목 | 값 |
| --- | --- |
| OS | Windows 11 |
| Node.js / pnpm | 24.20.0 / 10.34.7(Corepack) |
| JDK / Spring Boot | 21.0.12 / 4.2.0 |
| Chrome | 159.0.8154.60 |
| DB | H2 메모리, MySQL 호환 모드 |
| OAuth2 | `/test/login/{id}` 테스트 어댑터. 실제 JWT 3분 Access Token, 회전형 Refresh Token, CSRF 계약 사용 |
| LLM | `naisa.test-ai.enabled=true`일 때만 켜지는 결정적 `AiModelClient` 대역 |

실제 카카오와 GMS는 비밀키가 없는 로컬 환경에서 호출하지 않았다. 운영 코드의 외부 클라이언트는 기존 단위·통합 테스트로 검증했고, 실제 연동은 키가 있는 테스트 환경에서 별도로 실행해야 한다.

## 1~10단계 통합 검증

| 단계 | 자동 검증 근거 | 결과 |
| --- | --- | --- |
| 인증 만료·갱신·로그아웃 | `SocialLoginServiceTest`, `JwtAuthenticationIntegrationTest`, `UserAuthenticationIntegrationTest`, FE `authSession.test.ts`, `client.test.ts`, `authGuard.test.ts` | 최초/재로그인, 180초 토큰, 회전·이전 토큰 거부, 갱신 실패, 로그아웃 보호 경로 차단 통과 |
| 프로젝트·워크스페이스 권한 | `ProjectManagementIntegrationTest`, `WorkspaceSocketIntegrationTest`, FE 프로젝트·역할 테스트 | OWNER/EDITOR/VIEWER/비참여자 목록·상세·수정·삭제·소켓 편집 경계 통과 |
| 가구·배치 정합성 | `WorkspaceDocumentTest`, `layoutEditorStore.test.ts`, `operations.test.ts`, `geometry.test.ts` | 위치·회전·저장·복원과 페이지 복제 독립성 통과. 별도 서버 가구 원장 CRUD는 아직 구현되지 않아 “원본 수정·삭제 영향”은 적용 대상이 아님 |
| 다중 사용자 협업 | `WorkspaceSocketIntegrationTest`, `syncSession.test.ts`, `collaboration.mjs` | 서로 다른 속성·객체 편집 보존, 전파, 서버 최종 상태 일치 |
| 동일 가구 충돌 | `syncSession.test.ts` | 속성별 서버 도착 순서의 마지막 값이 남는 정책(LWW), 두 화면·서버 수렴 통과 |
| 네트워크 복구 | `syncSession.test.ts`, `WorkspaceSocketIntegrationTest` | 미전송 편집 재전송, 중복 1회 반영, 최신 상태 재동기화, 권한 회수·로그아웃 종료 통과 |
| 외부 공유·모바일 | `LayoutShareIntegrationTest`, FE 공유 API/보안 테스트, `mvp.mjs` | 만료·폐기·재발급·삭제·동시 발급과 비회원 모바일 3D·방 선택·가이드 통과 |
| MIBT·추천 연동 | `MibtIntegrationTest`, `MibtScoringServiceTest`, `ChatIntegrationTest`, `mvp.mjs` | 간단 10문항, 상세 30문항, submit/skip 경쟁, 최신 본인 결과 Tool, 결과 없음, 브라우저 추천 흐름 통과 |
| AI 데이터·응답 | `WorkspaceAiQueryIntegrationTest`, `ChatIntegrationTest`, `ChatStreamServiceTest`, FE SSE 테스트 | 프로젝트 경계, 대화 소유권, 본인 MIBT, Tool 반영, done/error/종료·재조회 통과 |
| MVP E2E | `frontend/tools/e2e/mvp.mjs` | 프로젝트·배치·공유와 MIBT·챗봇 두 시나리오 통과 |

## 재현한 결함

1. 테스트 로그인은 Spring Session만 만들고 FE가 요구하는 Refresh Token 쿠키를 발급하지 않았다. FE는 `/api/auth/refresh`에서 401을 받아 로그인 화면으로 돌아갔다.
2. 협업 픽스처 사용자는 MIBT 상태 기본값 `PENDING`이어서 인증을 고친 뒤에도 `/mibt/onboarding`으로 이동했다.
3. Refresh Token 갱신과 로그아웃이 같은 조상 토큰을 동시에 처리할 때 로그아웃이 먼저 끝나고 갱신이 자손 토큰을 뒤늦게 삽입하면 활성 토큰이 남았다.

테스트 전용 로그인에 실제 `TokenService`와 `AuthCookieService`를 연결하고, 협업 사용자의 온보딩 상태를 `SKIPPED`로 명시했다. 운영 소스와 실제 사용자 데이터는 바꾸지 않았다.
인증 경쟁 조건은 갱신·로그아웃 모두 기존 Refresh Token 행을 `FOR UPDATE`로 잠근 뒤 세션 단위 폐기 또는 회전을 수행하게 해 제거했다.

## 주요 API 측정

명령: `node tools/measure/api.mjs http://127.0.0.1:8080 100 50 10`. 100개 프로젝트 생성 뒤 10회 워밍업을 제외하고 50회 측정했다.

| 요청 | 중앙값 | p95 | 최대 | 응답 크기 중앙값 |
| --- | ---: | ---: | ---: | ---: |
| 프로젝트 목록 100건, 순차 | 5.5ms | 14.2ms | 17.3ms | 23,654B |
| 프로젝트 상세 | 3.9ms | 10.5ms | 14.0ms | 259B |
| 프로젝트 목록, 동시 10개 | 16.0ms | 23.5ms | 24.0ms | 23,654B |
| 워크스페이스 WebSocket init | 6.0ms | 10.3ms | 10.6ms | 240B |

MyBatis 호출 경로상 목록은 `COUNT + 목록` 2문장, 상세는 1문장이다. 워크스페이스 재연결은 권한·사용자·프로젝트·문서 4개 조회이며 첫 빈 문서 생성 때만 insert와 잠금 조회가 추가된다. 프로젝트 수에 따라 SQL 호출 횟수가 증가하는 N+1은 없다. H2 로컬 값이라 운영 MySQL·네트워크 SLO로 사용하지 않는다.

## 실시간 협업 측정

명령: `node tools/measure/collaboration.mjs http://127.0.0.1:4173 http://127.0.0.1:8080 20`.

화면 클릭부터 상대 화면 반영까지 20회의 중앙값은 12.3ms, p95 22.9ms, 최대 37.2ms였다. 편집 메시지는 218B, 전체 문서는 2,206B였다.

| 연결 | 초당 편집 | 전달 중앙값 / p95 / 최대 | 누락 | 서버와 같은 연결 |
| ---: | ---: | --- | ---: | ---: |
| 2 | 9.7 | 4.8 / 7.2 / 17.0ms | 0 / 100 | 2 / 2 |
| 10 | 48.2 | 3.0 / 5.3 / 14.0ms | 0 / 500 | 10 / 10 |
| 30 | 144.4 | 5.3 / 16.2 / 36.1ms | 0 / 1,500 | 30 / 30 |

같은 조건의 과거 개선 전후는 [공동 편집 측정](26-workspace-collaboration.md)과 [가구 100개 성능 측정](47-furniture-performance.md)에 있다. 이번 회귀 측정은 그 개선 뒤 기준을 벗어나지 않았고 새 병목이 확인되지 않아 `perf:` 제품 코드 커밋은 만들지 않았다.

## 재현 명령과 남은 검증

전체 실행 명령은 루트 [README](../../README.md#mvp-브라우저-e2e)에 있다.

- 실제 카카오 최초 동의·취소·재로그인: 카카오 테스트 앱 키와 등록된 Redirect URI가 필요하다.
- 실제 GMS 모델 품질·Tool 호출 선택: `GMS_KEY`가 있는 테스트 환경과 응답 평가 기준이 필요하다.
- MySQL 운영 규모 성능: Docker MySQL 또는 스테이징 데이터에서 같은 도구를 다시 실행해야 한다.
- Docker Compose smoke test: `powershell -ExecutionPolicy Bypass -File scripts/verify-docker.ps1`를 실행했으나 Docker Desktop Linux 엔진이 꺼져 이미지 빌드 전에 중단됐다. 엔진을 시작한 뒤 같은 명령으로 재실행해야 한다.
- 서버 가구 원장과 배치 인스턴스의 참조·삭제 정책: 현재 구현에 별도 원장이 없어 제품 구현 뒤 통합 검증해야 한다.
