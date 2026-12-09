# 검증 스크립트

로컬과 CI는 같은 PowerShell 스크립트를 호출한다. 모든 경로는 현재 셸 위치가 아니라 `scripts/`의 위치에서 저장소 루트를 계산한다.

## Windows PowerShell / PowerShell 7

```powershell
# 전체: npm ci → FE lint/typecheck/build → BE test/build
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify.ps1

# 영역별
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-frontend.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-backend.ps1
```

## macOS / Linux

PowerShell 7(`pwsh`)이 필요하다.

```bash
pwsh ./scripts/verify.ps1
```

- Frontend는 잠금 파일 기준 `npm ci`, 비변경 린트, 타입 검사, Vite 프로덕션 빌드를 순서대로 실행한다.
- Backend는 운영체제에 맞는 Gradle Wrapper로 `clean test build`를 실행한다.
- 실행하지 못한 검증은 통과로 기록하지 말고 사유와 위 재현 명령을 PR에 남긴다.
