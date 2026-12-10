# 검증 스크립트

로컬과 CI는 같은 PowerShell 스크립트를 호출한다. 모든 경로는 현재 셸 위치가 아니라 `scripts/`의 위치에서 저장소 루트를 계산한다.

## Windows PowerShell / PowerShell 7

```powershell
# 전체: npm ci → FE lint/typecheck/test/build → BE test/build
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

- Frontend는 잠금 파일 기준 `npm ci`, 비변경 린트, 타입 검사, 단위·Storybook 테스트, Vite 프로덕션 빌드, Storybook 빌드를 순서대로 실행한다. Storybook 테스트에는 설치된 Chrome이 필요하다.
- Backend는 운영체제에 맞는 Gradle Wrapper로 `clean test build`를 실행한다.
- Docker 검증은 `naisa-verify` 프로젝트로 이미지를 빌드하고 MySQL·Backend·Frontend를 기동한 뒤 Frontend, OpenAPI JSON, Swagger UI의 HTTP 200을 확인한다. Backend는 MySQL 헬스체크 통과 후 기동하므로 이 과정에서 DB 연결도 함께 검증한다. 검증 전용 컨테이너와 볼륨은 종료 시 제거하므로 일반 `naisa` 개발 볼륨에는 영향을 주지 않는다.
- 실행하지 못한 검증은 통과로 기록하지 말고 사유와 위 재현 명령을 PR에 남긴다.
