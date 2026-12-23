# 남이사 답변 Markdown 검증 (#194)

2026-12-23, Windows, Node 24.18.0 / pnpm 10.34.7 / Chrome에서 검증했다.
최신 main `70b82f4`를 기준으로 작업했다. 기존 통합 PR #191은 이미 머지되어 사용자 승인에 따라 별도 PR로 올린다.

## 적용 범위

- 일반 상담 `GeneralChatPanel`과 워크스페이스 프로젝트 상담 `ChatPanel`의 AI 본문에 `ChatMarkdown`을 공통 적용했다.
- 저장소에 기존 Markdown 렌더러가 없어 `markdown-it` 15.2.1을 추가했다. 파싱한 토큰을 허용한 태그·속성의 Vue 노드로 만들며 HTML 문자열 삽입과 `v-html`을 사용하지 않는다.
- 제목, 굵게·기울임, 번호·글머리 목록, 인용, 링크, 인라인 코드·코드 블록을 지원한다. 원시 HTML과 이미지 태그는 텍스트로 표시한다. 링크는 절대 HTTP·HTTPS·mailto만 허용하고 `target="_blank" rel="noopener noreferrer"`를 설정한다.
- SSE의 기존 순서별 `content += delta`와 원문 저장·조회 경로를 유지한다. 렌더러는 매번 현재 전체 `content`를 받는다. 사용자 질문, 추천 카드·미리보기·페이지 생성 버튼, 출처 UI도 유지한다.
- 긴 URL은 줄바꿈하고 코드 블록은 내부에서만 가로로 스크롤한다. 스크롤 영역에 키보드 포커스를 제공한다.

## 검증 결과

- `scripts/verify-frontend.ps1` 통과: 잠금 파일 설치, lint, 타입 검사, 단위·Storybook 테스트 **115개 파일·943개 테스트**, Vite 프로덕션 빌드, Storybook 빌드.
- 새 Storybook 3개: 요청한 예문·중첩 목록·인용·링크·코드의 DOM 서식, 원시 HTML·위험한 URL 차단, 긴 URL·코드의 너비와 접근성 검사.
- `frontend/tools/e2e/chat-markdown.mjs` 통과: 실제 두 패널 컴포넌트를 Chrome에서 실행하고 HTTP 내역 응답과 SSE 입력을 고정해 렌더링을 검증했다. 실제 AI·BE를 호출하는 연동 테스트는 아니다.
- 두 패널 모두 스트리밍 중 제목·굵게·코드 표시, 완료 후 전체 서식, 새로고침 후 이전 대화 재조회·복원, 일반 텍스트 질문을 확인했다. `**`와 코드 블록 구분자를 서로 다른 SSE 이벤트에 나누고, UTF-8 바이트·SSE 프레임도 7바이트씩 분할했다.
- 일반 상담의 localStorage에 저장된 AI 답변이 Markdown 원문 전체와 정확히 일치했다. 프로젝트 상담은 HTTP로 조회한 동일 원문에 같은 서식이 표시됐다.
- `<script>`·`<img onerror>`가 DOM 요소로 생기거나 실행되지 않았으며 javascript·data·file·상대 URL이 클릭 가능한 링크로 생기지 않았다.
- 프로젝트 답변 완료 후 출처·추천 카드·미리보기·새 페이지 버튼의 표시를 확인했다. 기존 출처·추천 카드 Storybook 동작 테스트도 전체 검증에 포함됐다.
- 360px 화면과 데스크톱에서 두 패널의 본문 가로 넘침이 없고 긴 코드는 블록 안에서만 스크롤됨을 DOM 너비로 확인했다. 페이지 JavaScript 오류는 없었다.

기존 도구 경고(React 사전 번들 참조, BE를 띄우지 않은 MIBT 이미지 프록시 요청, 번들 크기·중복 정적/동적 import)는 테스트·빌드 실패 없이 출력됐다. 마지막 lint 재검사에는 경고가 없었다. API·스키마 변경은 없으며 BE 검증과 실제 모델 호출은 수행하지 않았다.

## 재현

```powershell
# 저장소 루트
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-frontend.ps1

# 별도 터미널, frontend
pnpm dev --host 127.0.0.1

# frontend (실제 AI·BE 없이 실행)
node tools/e2e/chat-markdown.mjs http://127.0.0.1:5173 ../docs/assets/chat-markdown
```

## 화면

![일반 상담 스트리밍](../assets/chat-markdown/general-streaming.png)
![프로젝트 상담 스트리밍](../assets/chat-markdown/project-streaming.png)

[일반 완료](../assets/chat-markdown/general-complete.png) · [일반 모바일](../assets/chat-markdown/general-mobile.png) · [일반 이전 대화](../assets/chat-markdown/general-history.png)

[프로젝트 완료](../assets/chat-markdown/project-complete.png) · [프로젝트 모바일](../assets/chat-markdown/project-mobile.png) · [프로젝트 이전 대화](../assets/chat-markdown/project-history.png)
