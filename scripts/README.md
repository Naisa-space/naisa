# 검증 스크립트

문의 사진·관리자 읽기 전용 열람의 실제 FE·BE 검증은 [문의 첨부 검증](../docs/measurements/189-inquiry-attachments.md)의 실행 방법과 화면을 참고한다.

마이페이지 회원탈퇴는 [회원탈퇴 검증](../docs/measurements/account-withdrawal.md)에 전용 계정 기반 실제 연동·정책·검증 명령을 기록한다.

로컬과 CI는 같은 PowerShell 스크립트를 호출한다. 모든 경로는 현재 셸 위치가 아니라 `scripts/`의 위치에서 저장소 루트를 계산한다.

## Windows PowerShell / PowerShell 7

```powershell
# 전체: pnpm install → FE lint/typecheck/test/build → BE test/build
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify.ps1

# 영역별
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-frontend.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-backend.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-docker.ps1
```

## macOS / Linux

PowerShell 7(`pwsh`)이 필요하다.

```bash
pwsh ./scripts/verify.ps1
pwsh ./scripts/verify-docker.ps1
```

- Frontend는 잠금 파일 기준 `pnpm install --frozen-lockfile`, 비변경 린트, 타입 검사, 단위·Storybook 테스트, Vite 프로덕션 빌드, Storybook 빌드를 순서대로 실행한다. Storybook 테스트에는 설치된 Chrome이 필요하다.
- Backend는 운영체제에 맞는 Gradle Wrapper로 `clean test build`를 실행한다.
- Docker 검증은 `naisa-verify` 프로젝트로 이미지를 빌드하고 MySQL·Backend·Frontend를 기동한 뒤 Frontend, OpenAPI JSON, Swagger UI의 HTTP 200을 확인한다. Backend는 MySQL 헬스체크 통과 후 기동하므로 이 과정에서 DB 연결도 함께 검증한다. 검증 전용 컨테이너와 볼륨은 종료 시 제거하므로 일반 `naisa` 개발 볼륨에는 영향을 주지 않는다.
- `measure-db-health.sh`는 검증이 아니라 DB 준비 확인 방식을 비교하는 측정용이다. Docker와 bash가 필요하며 결과는 [측정 기록](../docs/measurements/24-db-healthcheck.md)에 있다.
- `frontend/tools/e2e/mvp.mjs`는 테스트 프로필 Backend와 Vite를 별도 터미널에서 켠 뒤 프로젝트 생성부터 외부 모바일 공유, MIBT, 남이사 SSE와 대화 재조회까지 검증한다. 실행 명령은 루트 [README](../README.md#mvp-브라우저-e2e)에 있다.
- `frontend/tools/measure/api.mjs`는 H2 테스트 데이터 100건, 50회, 동시 요청 10개 같은 조건을 인자로 받아 프로젝트 목록·상세와 워크스페이스 초기 조회를 측정한다.
- `frontend/tools/measure/collaboration.mjs`는 두 브라우저 화면 반영과 2·10·30 연결의 이벤트 누락·지연·최종 상태를 측정한다.
- 실행하지 못한 검증은 통과로 기록하지 말고 사유와 위 재현 명령을 PR에 남긴다.
