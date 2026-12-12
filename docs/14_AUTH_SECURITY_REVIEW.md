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

## WebSocket 인증

- 브라우저의 `Sec-WebSocket-Protocol` JWT는 Spring Security 필터에서 업그레이드 인가보다 먼저 검증한다.
- Bearer와 서브프로토콜 연결 모두 JWT의 실제 만료 시각을 연결에 보존한다.
- 만료된 연결은 주기 검사에서 닫고, 만료 이후 도착한 편집 메시지는 즉시 거부한다.
- 인증 거부는 재로그인이 필요한 상태로, 일시적 토큰 조회·네트워크 실패는 자동 재연결 가능한 상태로 구분한다.
