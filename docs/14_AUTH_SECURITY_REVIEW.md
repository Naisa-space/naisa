# 인증·WebSocket 보안 결정 기록

## 운영 JWT 서명키

- 운영 환경은 UTF-8 기준 32바이트 이상의 영속 `JWT_SECRET`이 없으면 기동하지 않는다.
- 임시 서명키 생성은 `allow-ephemeral-secret`을 명시한 local/test 환경에서만 허용한다.
- 키를 변경하면 기존 Access/Refresh JWT는 의도대로 무효화된다. 무중단 키 회전이 필요해지면 `kid` 기반 다중 키 검증을 별도 도입한다.

## Refresh Token Rotation과 로그아웃

- Refresh Token은 로그인별 `session_id` 계보로 묶는다.
- 회전과 로그아웃이 겹쳐도 로그아웃은 해당 로그인에서 파생된 계보 전체를 폐기한다.
- 다른 기기의 로그인은 별도 `session_id`이므로 함께 로그아웃시키지 않는다.
- 회전 커밋 뒤 HTTP 응답이 유실되면 이전 토큰 재사용을 허용하지 않고 재로그인을 요구한다. 탈취 토큰의 재사용 창을 만들지 않는 fail-closed 정책이다.
- 같은 탭의 갱신 Promise와 브라우저 탭 간 Web Locks(`naisa-refresh-token`)로 Refresh Token 회전을 직렬화한다.
  Web Locks 미지원 브라우저에서는 탭 내부 직렬화만 유지하며, 회전 충돌이 발생하면 재사용을 허용하지 않고 재로그인을 요구한다.
- BroadcastChannel은 Access Token을 저장하지 않고 탭의 메모리 사이에서만 최신 토큰·로그아웃을 전달한다.
  로그아웃이나 계정 변경 뒤 도착한 이전 갱신 응답은 인증 세대가 달라 폐기한다.

## 인증 쿠키

- Refresh/Access handoff 쿠키는 `HttpOnly`, `SameSite=Lax` 정책을 유지한다.
- 로컬 HTTP 개발은 `AUTH_COOKIE_SECURE=false`를 사용한다. HTTPS 운영 환경은
  `AUTH_COOKIE_SECURE=true`를 필수로 설정해 인증 쿠키에 `Secure`를 강제한다.
- `SESSION_COOKIE_SECURE`는 기존 서버 세션 쿠키 설정이며 `AUTH_COOKIE_SECURE`와 별도로 유지한다.

## WebSocket 인증

- 브라우저의 `Sec-WebSocket-Protocol` JWT는 Spring Security 필터에서 업그레이드 인가보다 먼저 검증한다.
- Bearer와 서브프로토콜 연결 모두 JWT의 실제 만료 시각을 연결에 보존한다.
- 만료된 연결은 주기 검사에서 닫는다. 편집은 수신 시점과 프로젝트 잠금 획득 직후에 다시
  만료를 확인해, 잠금을 기다리는 동안 토큰이 만료돼도 저장하거나 전파하지 않는다.
- 인증 거부는 재로그인이 필요한 상태로, 일시적 토큰 조회·네트워크 실패는 자동 재연결 가능한 상태로 구분한다.
