# FE 컨벤션

> 코드 스타일·Git 규칙은 [Git 컨벤션](./git-convention.md)을 따르고, 여기엔 FE만의 약속만 적어요.

**스택**: Vue 3 · TypeScript · Vue Router · Pinia · Three.js · Axios · Vite
**구조**: [Feature-Sliced Design (FSD)](https://feature-sliced.design/kr/)

## 실행

```bash
cd frontend
npm install
cp .env.example .env.local   # 처음 한 번
npm run dev                  # http://localhost:5173  (/api → localhost:8080 프록시)
npm run lint                 # 커밋 전
```

## 폴더 구조 (FSD)

```
src/
├── app/        # 앱 진입점: main.ts, App.vue, router, 전역 스타일
├── pages/      # 화면(라우트) 단위.          예) home, login, mypage
├── widgets/    # 여러 feature를 묶은 큰 UI 블록. 예) header, furniture-editor
├── features/   # 사용자 행동 단위.            예) auth-login, invite-member, request-quote
├── entities/   # 비즈니스 대상(도메인).       예) user, workspace, furniture, moving-item, quote
└── shared/     # 도메인과 무관한 공통 코드
    ├── api/    #   axios 인스턴스(apiClient)
    ├── config/ #   환경변수
    ├── lib/    #   유틸 함수
    └── ui/     #   공통 컴포넌트 (Button, Modal ...)
```

각 slice(`pages/login`, `entities/user` ...) 안은 **segment**로 나눠요. 필요한 것만 만들기.

```
entities/user/
├── ui/        # 컴포넌트 (UserAvatar.vue)
├── model/     # Pinia store, 타입
├── api/       # 이 도메인의 서버 호출 함수
└── index.ts   # Public API — 밖에서는 이 파일로만 import
```

## 약속

- **import는 아래 방향으로만**: `app → pages → widgets → features → entities → shared`
  - 같은 레이어끼리 import X (`features/a` → `features/b` X)
  - slice 내부 파일 직접 import X → `import { UserAvatar } from '@/entities/user'`
- 컴포넌트 파일명은 PascalCase (`LoginForm.vue`), 폴더(slice)명은 kebab-case (`auth-login`)
- 서버 호출은 각 slice의 `api/`에서만, `shared/api`의 `apiClient`로. 화면에서는 함수만 불러 쓰기
- 전역 상태(Pinia)는 여러 화면이 같이 쓰는 값만 (로그인 정보 등) → `entities/*/model` 또는 `features/*/model`
- 환경변수는 `.env.local` (커밋 X), 예시는 `.env.example`로 공유. 이름은 `VITE_` 로 시작
- API 응답 형식이 바뀌면 BE 담당과 API 명세서부터 맞추기

## 화면 목록 · 라우팅

| 화면 | URL | 로그인 필요 | 담당 |
| --- | --- | --- | --- |
| 메인 | / | X |  |
| 로그인 | /login | X |  |
| 마이페이지 | /mypage | O |  |
