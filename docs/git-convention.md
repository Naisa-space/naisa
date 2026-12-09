# Git 컨벤션

> 한 줄 요약: **main은 항상 실행되는 상태**로 두고, 작업은 짧은 브랜치에서 → PR → Squash Merge.
> (GitHub Flow + Conventional Commits)

## 1. 브랜치 전략 — GitHub Flow

- `main` : 언제든 시연 가능한 상태. **직접 push 금지**, PR로만 머지
- 작업 브랜치 : 이슈 1개 = 브랜치 1개. 1~2일 안에 머지할 수 있는 크기로
- 머지된 브랜치는 삭제 (GitHub 자동 삭제)
- 발표·배포 직전 버전은 태그로 남기기: `git tag v1.0.0 && git push --tags`

## 2. 브랜치 이름

```
타입/이슈번호-작업내용
```

- `feat/12-login-page` · `feat/15-kakao-login-api` · `fix/27-token-refresh` · `refactor/31-user-service`
- 소문자 + 하이픈(-), 한글·공백 X
- 한 브랜치에서 FE와 BE를 같이 고쳐도 OK. 대신 **커밋은 FE/BE 나눠서**

## 3. 커밋 메시지 — Conventional Commits

```
타입(범위): 무엇을 했는지
```

```
feat(fe): 로그인 페이지 UI 구현
feat(be): 카카오 로그인 API 추가
fix(be): 토큰 만료 시 500 에러 수정
refactor(fe): 공통 Button 컴포넌트 분리
chore: eslint·prettier 설정 추가
```

| 타입 | 언제 쓰나요 |
| --- | --- |
| feat | 새 기능 |
| fix | 버그 수정 |
| refactor | 동작은 그대로, 코드만 개선 |
| style | 포맷·세미콜론 등 코드 스타일 (화면 디자인 변경은 feat/fix) |
| docs | README·문서 |
| test | 테스트 추가·수정 |
| chore | 설정·빌드·패키지 등 기타 |

- 범위(scope): `fe` / `be` / 생략(공통·설정)
- 제목은 50자 안팎, 마침표 X, 한국어 OK
- 커밋 1개 = 한 가지 일. 본문은 필요할 때만
- PR을 Squash 머지하니까 **PR 제목만 형식을 확실히** 지키면 되고, 작업 중 커밋은 조금 자유로워도 괜찮아요

## 4. 매일 작업 흐름

1. 이슈 만들기 (또는 배정받기)
2. `git switch main && git pull`
3. `git switch -c feat/12-login-page`
4. 작업하고 커밋
5. 올리기 전에 최신 main 반영: `git pull origin main` (충돌은 그 자리에서 해결)
6. `git push -u origin feat/12-login-page` → PR 생성 (템플릿 자동 적용)
7. 리뷰 1명 승인 → **Squash and merge** → 브랜치 자동 삭제

## 5. 공통 vs FE vs BE

### 공통 (모두 지키기)

- main 직접 push 금지, 다른 사람 브랜치에 push할 땐 먼저 말하기
- `.env`, API 키, 비밀번호는 **절대 커밋 X**
- 커밋 전 로컬에서 실행되는지 확인
- FE·BE를 같이 고쳤으면 커밋을 나누기: `feat(be): ...` → `feat(fe): ...`

### FE에서는

- scope는 `fe`
- 커밋 전 `npm run lint` (가능하면 저장 시 prettier 자동 포맷)
- 커밋 X: `node_modules/`, `dist/`, `.env.local`
- 패키지 추가하면 `package-lock.json`도 같이 커밋 → `chore(fe): axios 추가`

### BE에서는

- scope는 `be`
- 커밋 전 `./gradlew build` (테스트 포함) 통과
- 커밋 X: `build/`, `.gradle/`, `.idea/`, `application-secret.yml` 같은 비밀 설정
- 비밀 설정 값은 깃이 아니라 팀 채널로 공유
- DB 스키마가 바뀌면 ERD 페이지, API가 바뀌면 API 명세서도 같이 수정하고 FE에 알리기

## 6. 레포 구조 — 모노레포

한 레포에 `/frontend`, `/backend` 폴더. 이슈·PR을 한 곳에서 관리해요.
