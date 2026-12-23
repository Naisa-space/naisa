# 회원탈퇴 검증

2026-12-23, Windows / JDK 21 / Node 24.18.0 / pnpm 10.34.7 / Chrome. 전용 계정을 실행마다 새로 만들어 검증했으며 기존 시연·실사용 계정은 탈퇴시키지 않았다.

## 적용 정책

사용자가 확인한 기준은 **계정만 비활성화·데이터 보존, 진행 중 거래가 있으면 차단**이다. 회원 행·워크스페이스·참여자·평면도·가구·공유·문의/사진·거래·리뷰·MIBT·AI 이력을 지우지 않는다. 기존 협업·공유는 유지한다.

보존 기간, 워크스페이스 소유권 이전, 문의 사진 등 최종 삭제/익명화, 재가입·복구, 탈퇴한 업체 관리자의 운영 상태 전환은 별도 정책 확인이 필요하다. 이번 변경에 자동 삭제나 자동 이전을 넣지 않았다.

## 검증

- 최신 `main`(`dece997`, 문 종류·연결 공간 변경)을 통합한 뒤 전체 검증했다.
- `scripts/verify-frontend.ps1`: lint·타입 검사·단위/Storybook 테스트 940개·Vite/Storybook 빌드 통과.
- `scripts/verify-backend.ps1`: clean test build 통과. 637개 중 606개 통과, 기존 Docker/MySQL 22개 및 외부 AI 평가·측정 조건부 9개는 실행 환경이 없어 제외했다. MySQL 마이그레이션 실행은 검증하지 않았다.
- `AccountWithdrawalIntegrationTest`: 서버 문구의 정확한 공백·마침표·현재 닉네임 검사, 요청 ID 위조 방지, 로그인/CSRF, 전 기기 토큰 폐기·쿠키 정리, 이전 Access/Refresh/handoff·재로그인 차단, 소유 작업·문의·거래 보존, 진행 중 견적·모든 매칭 상태의 양쪽 당사자 차단, 갱신/탈퇴 동시 실행을 검사한다.
- `WithdrawAccount.stories.ts`: 버튼이 모달만 여는지, 오타·마침표·공백 불일치, 취소/닫기 초기화, 실패 안내·입력 보존을 확인했다.
- 실제 FE·BE 연동 `withdrawal.mjs`: 입력칸 Enter도 탈퇴 요청을 보내지 않는지, 서버 닉네임 변경 시 이전 확인 문구가 거부되는지, 명시적인 확정·중복 클릭 방지, 성공 후 홈·로그인 초기화·인증 쿠키 제거, 이전 토큰 거부 및 관리자 문의/워크스페이스 보존을 확인했다. 탈퇴 전에 이미 열린 워크스페이스 WebSocket도 커밋 후 4403으로 닫혔다.
- 기존 `inquiry.mjs` 실제 연동도 다시 실행해 사진 첨부·관리자 열람·수정 API/WebSocket 차단·삭제 상태를 확인했다.

## 재현

JDK 21과 pnpm을 준비하고, 새 테스트 프로필 프로세스를 사용한다.

```powershell
# 터미널 1, 저장소 루트
cd backend
.\gradlew.bat bootTestRun --args="--spring.profiles.active=test --naisa.frontend-base-url=http://localhost:5173 --spring.sql.init.data-locations=classpath:inquiry-users.sql --naisa.storage.local-dir=../.local/withdrawal-files"

# 터미널 2, 저장소 루트
cd frontend
$env:VITE_BACKEND_BASE_URL = 'http://localhost:5173'
pnpm dev

# 터미널 3, 저장소 루트
cd frontend
node tools/e2e/withdrawal.mjs http://localhost:5173 ../docs/assets/withdrawal
node tools/e2e/inquiry.mjs http://localhost:5173 http://localhost:8080
```

![현재 서버 닉네임 재검증 실패](../assets/withdrawal/01-withdrawal-rejected.png)

![회원탈퇴 확인](../assets/withdrawal/02-withdrawal-confirmation.png)
