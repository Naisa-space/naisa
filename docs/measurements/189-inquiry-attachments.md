# 문의 사진·관리자 워크스페이스 열람 검증 (#189)

2026-12-23, Windows, Node 24.18.0 / pnpm 10.34.7 / JDK 21 / Chrome에서 검증했다.

## 결과

- `scripts/verify-frontend.ps1`: lint, 타입 검사, 단위·Storybook 테스트 913개, Vite 빌드, Storybook 빌드 통과.
- `scripts/verify-backend.ps1`: clean test build 통과. 626개 중 595개 통과, 31개 건너뜀. 새 문의 통합 테스트 7개는 모두 실행·통과했다.
- 건너뛴 기존 테스트: Docker 데몬이 없는 환경의 MySQL Testcontainers 테스트 22개, 별도 실행 옵션·AI 외부 연동이 필요한 평가·측정 테스트 9개. MySQL 마이그레이션 실행은 이 환경에서 검증하지 않았다.
- `frontend/tools/e2e/inquiry.mjs`: 테스트 프로필의 실제 BE·H2와 실제 Vite FE를 연결해 아래 흐름을 확인했다. HTTP·WebSocket 응답을 모킹하지 않았다.

## 실제 연동 확인

1. 서버 프로젝트를 생성하고 워크스페이스 UI에서 예시 평면도·가구를 저장했다. 기존 이미지 저장·편집 기능으로 원본 이미지도 저장했다.
2. 헤더의 문의하기로 이동하면 현재 워크스페이스가 기본 선택됐다. 사진 선택·미리보기·제거·재선택 후 multipart 문의 접수가 201이었다.
3. 관리자가 문의를 펼쳐 인증된 사진을 실제 디코딩했다. 다른 회원의 같은 사진 요청과 타인 워크스페이스 연결은 403이었다.
4. 관리자 워크스페이스 화면에서 저장된 방·가구와 원본 이미지를 확인했다. 카메라 회전·확대 후 캔버스가 바뀌고, 서버 문서는 동일했다. 편집·저장·초대·공유 버튼과 실시간 접속은 없었다.
5. 관리자 열람 계정의 프로젝트 수정·버전 저장·초대 링크 생성·공유 발급 요청이 모두 403이었다. 같은 계정의 WebSocket 접속도 403이었다.
6. VIEWER의 문의 연결은 201, 첨부 없는 문의는 201·빈 사진 목록·워크스페이스 조회 404였다. 연결 프로젝트 삭제 후 워크스페이스는 404, 문의의 비공개 사진은 계속 열렸다. 모바일 화면도 확인했다.

BE 통합 테스트는 위 권한 외에 관리자 역할 회수, 이미지 형식·빈 파일·10MiB 초과·장수 제한, 비회원 첨부 차단, 임의 평면도 이미지 ID 차단, 파일·문의 트랜잭션 롤백을 검사한다. 기존 비회원 텍스트 문의·CSRF·접수 제한·처리 상태 테스트도 유지했다.

## 재현

빈 테스트 DB로 실행한다. 테스트 계정 로그인 도구는 테스트 소스에만 있고 배포 JAR에는 들어가지 않는다.

```powershell
# 터미널 1, 저장소 루트 (JDK 21)
cd backend
.\gradlew.bat bootTestRun --args="--spring.profiles.active=test --naisa.frontend-base-url=http://localhost:5173 --spring.sql.init.data-locations=classpath:inquiry-users.sql --naisa.storage.local-dir=../.local/inquiry-files"

# 터미널 2, 저장소 루트
cd frontend
$env:VITE_BACKEND_BASE_URL = 'http://localhost:5173'
pnpm dev

# 터미널 3, 저장소 루트
cd frontend
node tools/e2e/inquiry.mjs http://localhost:5173 http://localhost:8080 ../docs/assets/inquiry
```

## 화면

![사용자 사진·워크스페이스 첨부](../assets/inquiry/01-user-attachment.png)

![관리자 문의 상세](../assets/inquiry/02-admin-detail.png)

![읽기 전용 워크스페이스](../assets/inquiry/03-read-only-workspace.png)

![삭제된 워크스페이스·모바일](../assets/inquiry/04-deleted-workspace-mobile.png)
