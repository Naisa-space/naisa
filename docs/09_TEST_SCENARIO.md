# 초기 검증 시나리오

## 공통

| ID | 시나리오 | 기대 결과 |
| --- | --- | --- |
| INIT-001 | 저장소 루트에서 `./scripts/verify.ps1` 실행 | Frontend와 Backend 검증이 모두 성공한다. |
| INIT-002 | Markdown 상대 링크 검사 | 저장소 내부 링크가 실제 파일을 가리킨다. |
| INIT-003 | CI에서 PR 또는 main push 검증 | 로컬과 동일한 스크립트가 실행된다. |

## Frontend

| ID | 시나리오 | 기대 결과 |
| --- | --- | --- |
| FE-001 | `pnpm install --frozen-lockfile` | lockfile 기준 설치가 성공한다. |
| FE-002 | lint·typecheck·build | 모두 오류 없이 완료된다. |
| FE-003 | 개발 서버 기동 후 `/` 요청 | HTTP 200과 기본 화면을 반환한다. |

## Backend

| ID | 시나리오 | 기대 결과 |
| --- | --- | --- |
| BE-001 | Gradle Wrapper `clean test build` | 테스트와 패키징이 성공한다. |
| BE-002 | `test` 프로필로 애플리케이션 기동 | 외부 MySQL 없이 H2로 기동한다. |
| BE-003 | 기동 후 `/v3/api-docs` 요청 | HTTP 200과 OpenAPI 문서를 반환한다. |

실제 업무 기능 테스트는 구현 시 [PRD](01_PRD.md), [MVP 범위](02_MVP_SCOPE.md), [사용자 흐름](03_USER_FLOW.md)의 정상·빈 상태·오류·복귀 조건을 시나리오로 추가한다.

