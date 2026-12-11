# API 명세

## 확인 상태

2026-12-09 공개 Notion의 `API 명세서` 페이지를 직접 확인했으나 제목 외 본문이 비어 있었다. 따라서 HTTP 메서드, 경로, 인증, 요청·응답 필드, 상태 코드와 오류 예시는 원문에서 확인할 수 없으며 이 문서에서 추정해 채우지 않는다.

- 원문: [API 명세서](https://quaint-talk-6c5.notion.site/4102205acd88806eba0fdeff719ff94e)
- 적용 상태: 미작성/팀 확인 필요
- Swagger 의존성은 초기 프로젝트에 포함되어 있지만 현재 업무 API 계약을 의미하지 않는다.

## 초기 공통 응답 계약

업무 API의 세부 필드는 미정이지만 초기 하네스에서는 성공 여부와 결과 또는 오류를 다음 공통 외피로 반환한다. `data`와 `error` 중 값이 없는 필드는 JSON에서 생략한다.

```json
{
  "success": true,
  "data": {}
}
```

```json
{
  "success": false,
  "error": {
    "code": "COMMON_400",
    "message": "잘못된 요청입니다."
  }
}
```

도메인 API를 확정할 때 오류 코드와 메시지, 필요한 상세 필드를 이 문서에 추가하고 Backend·Frontend 계약 테스트를 함께 갱신한다.

## API 구현 전 필수 결정

각 API는 구현 전에 다음 형식으로 이 문서와 Notion 원문을 함께 갱신한다.

| 항목 | 필수 내용 |
| --- | --- |
| 식별 | 기능 ID/REQ ID, HTTP 메서드, `/api/...` 경로 |
| 인증·권한 | 비회원/회원/소유자/EDITOR/VIEWER, JWT·세션 방식 |
| 요청 | path/query/header/body 필드, 타입, 필수 여부, 제약, 예시 |
| 응답 | 상태별 HTTP 코드, 필드, 타입, NULL 여부, 예시 |
| 오류 | 안정적인 오류 코드, 사용자 메시지, 상세 필드, 복구 방법 |
| 멱등·동시성 | 재시도 키, 객체/배치 버전, 충돌 응답 |
| 영향 | Backend DTO/테스트, Frontend 타입·호출·상태 처리 |

## 문서 간 미확정 계약

- 인증은 이메일/비밀번호, Google/Kakao OAuth2, JWT가 서로 다른 문서에 적혀 있다.
- 도메인별 오류 코드와 상태 코드는 미정이며 위 초기 공통 응답 외피를 기반으로 확정해야 한다.
- 공유 링크의 비회원 접근, 초대 토큰, AI 대화의 인증·보존 범위가 미정이다.
- ERD에는 `create_key`, `row_version`, `head_seq`가 있으나 HTTP 전달 위치와 충돌 응답 형식은 미정이다.

## 3단계 프로젝트 관리 계약

### 적용 결정

- `move_project` 한 건이 이사 준비 프로젝트이자 1:1 워크스페이스다. 별도 워크스페이스 테이블을 만들지 않으며 모든 응답의 `workspaceId`는 프로젝트 `id`와 같다.
- 소유자는 `move_project.owner_id`, 참여자는 `project_member`에 기록한다. 소유자를 멤버 테이블에 중복 저장하지 않는다.
- OWNER만 프로젝트 이름·이사 예정일·주소를 수정하고 프로젝트를 삭제할 수 있다. EDITOR와 VIEWER는 목록·상세 조회와 워크스페이스 진입만 가능하다.
- 프로젝트 삭제는 `deleted_at` 소프트 삭제다. 연관 워크스페이스 데이터의 연쇄 삭제 정책이 확정되지 않아 자식 데이터를 삭제하지 않는다.
- 생성 요청의 `createKey`는 UUID이며 `(owner_id, create_key)`로 중복 생성을 막는다. 같은 소유자가 같은 키로 재시도하면 기존 프로젝트를 반환한다. 삭제된 프로젝트의 키를 재사용하면 `409 PROJECT_409`다.
- 목록은 최근 수정 시각, 프로젝트 ID 내림차순으로 정렬한다. `page`는 0부터, `size`는 1~100이며 기본값은 20이다.

### API 목록

| 기능 | 메서드·경로 | 권한 | 성공 |
| --- | --- | --- | --- |
| 프로젝트 생성 | `POST /api/projects` | 가입 완료 회원 | `200`, 생성 또는 같은 키의 기존 프로젝트 |
| 소유·참여 목록 | `GET /api/projects?page=0&size=20` | 가입 완료 회원 | `200`, 페이징 목록 |
| 프로젝트 상세 | `GET /api/projects/{projectId}` | OWNER/EDITOR/VIEWER | `200`, 프로젝트 상세 |
| 프로젝트 수정 | `PUT /api/projects/{projectId}` | OWNER | `200`, 수정된 프로젝트 |
| 프로젝트 삭제 | `DELETE /api/projects/{projectId}` | OWNER | `200`, `data` 없음 |

모든 API는 Spring Security 세션을 사용한다. 상태 변경 요청은 `X-XSRF-TOKEN` 헤더가 필요하다. 요청 본문으로 `ownerId`, `creatorId`, `workspaceId`를 받지 않는다.

### 생성·수정 요청

```json
{
  "name": "우리 집 이사",
  "moveDate": "2027-02-20",
  "address": "서울시 마포구",
  "createKey": "0a69ef43-a2c5-46e1-bb98-6e7eb5310c64"
}
```

`name`은 앞뒤 공백을 제거한 뒤 1~100자여야 한다. `moveDate`와 `address`는 선택 입력이며 생략 또는 `null`이면 저장하지 않는다. 날짜를 입력할 경우 MySQL `DATE` 범위인 1000-01-01~9999-12-31의 한국 현지 날짜여야 하고, 주소는 공백 제거 후 255자 이하여야 한다. 범위 밖 값은 `400 COMMON_400`이다. `createKey`는 버전 제한 없는 표준 8-4-4-4-12 UUID 문자열(UUIDv7 포함)이다. 수정은 `name`, `moveDate`, `address`만 받으며 생략한 선택 필드는 `null`로 지운다. 평면도 파일은 이 API에 포함되지 않고 현재 브라우저의 워크스페이스 편집기에서 등록한다.

### 프로젝트 응답

```json
{
  "success": true,
  "data": {
    "id": 31,
    "workspaceId": 31,
    "name": "우리 집 이사",
    "moveDate": "2027-02-20",
    "address": "서울시 마포구",
    "role": "OWNER",
    "owner": { "id": 7, "displayName": "나이사" },
    "participantCount": 0,
    "createdAt": "2026-12-10T09:30:00",
    "updatedAt": "2026-12-10T09:30:00"
  }
}
```

목록의 `data`는 `content`, `page`, `size`, `totalElements`, `totalPages`를 포함하고 `content`의 각 항목은 위 프로젝트 응답과 같다. 한 사용자가 소유자이면서 잘못된 멤버십 행이 있더라도 목록에는 한 번만 나타난다.

### 프로젝트 오류

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `400` | `COMMON_400` | 유효하지 않은 이름·날짜·UUID·페이징 값 |
| `401` | `COMMON_401` | 비로그인·만료 세션 |
| `403` | `USER_403` | 가입 미완료 회원 |
| `403` | `PROJECT_403` | 비참여자 조회 또는 OWNER가 아닌 수정·삭제 |
| `404` | `PROJECT_404` | 없거나 삭제된 프로젝트 |
| `409` | `PROJECT_409` | 삭제된 프로젝트의 생성 키 재사용 |

## 2단계 회원·카카오 인증 계약

### 적용 결정

- 제공자는 카카오 하나이며 카카오 회원번호(`id`)를 `oauth_identity(provider, subject)`로 저장한다.
- 카카오 동의항목은 `profile_nickname`, `account_email`만 요청한다. 닉네임과 이메일은 최초 입력 기본값이며, 이메일로 회원을 식별·병합하지 않는다.
- 신규 계정은 `signup_completed=false`로 생성한다. 표시 이름 확인을 마쳐야 일반 서비스 API를 사용할 수 있다. 기존 회원도 미완료 상태면 동일하게 입력 화면으로 보낸다. 전화번호·생일·성별 등은 수집하지 않는다.
- 나이사 인증은 Spring Security 서버 세션과 `HttpOnly` `NAISA_SESSION` 쿠키를 사용한다.
- 세션 유효 시간은 마지막 요청 기준 30분이다. 만료·무효 세션으로 보호 API를 호출하면 `401 COMMON_401`을 반환한다.
- 상태 변경 요청은 `XSRF-TOKEN` 쿠키와 `X-XSRF-TOKEN` 헤더를 사용한다. 개발 FE Origin은 `http://localhost:5173`이며 자격 증명 요청을 허용한다.

### API 목록

| 기능 | 메서드·경로 | 인증 | 성공 |
| --- | --- | --- | --- |
| 카카오 로그인 시작 | `GET /oauth2/authorization/kakao` | 공개 | 카카오 인가 화면으로 `302` |
| 카카오 서버 콜백 | `GET /login/oauth2/code/kakao` | 공개, 카카오 호출 | 성공 시 FE `/auth/callback?status=success`, 실패·취소 시 FE `/login?error=oauth_failed`로 `302` |
| CSRF 토큰 | `GET /api/auth/csrf` | 공개 | `200`, 토큰 응답과 `XSRF-TOKEN` 쿠키 |
| 로그아웃 | `POST /api/auth/logout` | 세션, CSRF | `200`, 세션·인증·쿠키 무효화 |
| 내 정보 조회 | `GET /api/users/me` | 세션 | `200`, 현재 사용자 |
| 내 정보 수정 | `PUT /api/users/me` | 세션, CSRF | `200`, 수정된 현재 사용자 |
| 가입 완료 | `POST /api/users/me/signup` | 세션, CSRF, 미완료 회원 | `200`, 완료된 현재 사용자 |

카카오 앱에는 `KAKAO_REDIRECT_URI`와 완전히 같은 Redirect URI를 등록한다. 기본 로컬 값은
`http://localhost:8080/login/oauth2/code/kakao`다. `KAKAO_LOGIN_KEY`에는 REST API 키를 설정하고,
REST API 키의 Client Secret이 활성화된 앱은 `KAKAO_CLIENT_SECRET`을 설정한다.

### 내 정보 응답

```json
{
  "success": true,
  "data": {
    "id": 1,
    "displayName": "카카오 닉네임",
    "email": "user@example.com",
    "signupCompleted": false,
    "provider": "KAKAO",
    "createdAt": "2026-12-10T09:30:00",
    "mibtOnboardingStatus": "PENDING",
    "latestMibtResult": null
  }
}
```

`PUT /api/users/me` 요청은 다음과 같다. 변경 가능한 필드는 표시 이름 하나이며 공백이 아니고 60자 이하여야 한다.

```json
{
  "displayName": "새 표시 이름"
}
```

`POST /api/users/me/signup`은 `{ "displayName": "표시 이름" }`을 받는다. 앞뒤 공백을 제거한 1~60자만 허용한다. 이미 완료한 계정의 재요청은 `409 USER_409`이며, 누락·공백·초과는 `400 COMMON_400`이다. 내 정보 조회와 가입 완료, 로그아웃을 제외한 `/api/**`는 미완료 회원에게 `403 USER_403`을 반환한다. 가입 완료 후 FE는 원래 목적지 또는 `/mypage`로 이동한다.

### 인증 오류

```json
{
  "success": false,
  "error": {
    "code": "COMMON_401",
    "message": "로그인이 필요합니다."
  }
}
```

인증은 되었지만 권한이 없으면 HTTP `403`과 `COMMON_403`을 사용한다. 입력 검증 실패는 HTTP `400`과
`COMMON_400`을 사용한다. 로그인 실패·취소의 외부 오류 상세는 URL에 노출하지 않고 고정 코드
`oauth_failed`만 FE에 전달한다.
세션이 만료된 상태에서 정보 수정처럼 CSRF 검사가 필요한 보호 API를 호출해도 `401 COMMON_401`을
반환한다. 인증된 사용자가 CSRF 토큰 없이 변경을 요청하면 `403 COMMON_403`을 반환한다.

## 7단계 MIBT 인테리어 선호도 검사 계약

### 적용 결정

- 인증과 가입을 완료한 본인만 문항·결과에 접근한다. 상태 변경 API는 CSRF 토큰이 필요하다.
- 간단 검사는 `QUICK`/`quick-v1` 10문항, 심층 검사는 `DETAILED`/`detailed-v1` 30문항이다.
- 채점표는 서버 자원이며 문항 조회 응답에 포함하지 않는다. 유형과 점수는 서버가 계산한다.
- 결과 저장, 회원 최근 결과 연결, 온보딩 완료 전환은 한 트랜잭션이다.

### API 목록

| 기능 | 메서드·경로 | 인증 | 성공 |
| --- | --- | --- | --- |
| 활성 문항 조회 | `GET /api/mibt/questions?mode=QUICK` | 가입 완료 세션 | `200`, 버전과 문항 세트 |
| 응답 제출 | `POST /api/mibt/results` | 가입 완료 세션, CSRF | `200`, 저장된 결과와 추천 |
| 결과 이력 | `GET /api/mibt/results` | 가입 완료 세션 | `200`, 최신순 본인 이력 |
| 최근 결과 | `GET /api/mibt/results/latest` | 가입 완료 세션 | `200`, 최근 결과 |
| 결과 상세 | `GET /api/mibt/results/{resultId}` | 가입 완료 세션, 본인 | `200`, 결과 상세 |
| 온보딩 건너뛰기 | `POST /api/mibt/onboarding/skip` | 가입 완료 세션, CSRF | `200`, 결과 생성 없음 |

### 문항 조회 응답

```json
{
  "success": true,
  "data": {
    "mode": "DETAILED",
    "version": "detailed-v1",
    "totalCount": 30,
    "questions": [{
      "id": "D01",
      "text": "살고 싶은 거실은?",
      "displayMode": "IMAGE",
      "displayOrder": 1,
      "options": [{
        "id": "D01_A",
        "label": "햇살과 포근함 / 묵직한 로프트 / 컬러와 예술",
        "displayOrder": 1,
        "imageUrl": "/mibt/images/D01_A.webp",
        "imageAlt": "햇살과 포근함 / 묵직한 로프트 / 컬러와 예술"
      }]
    }]
  }
}
```

### 제출 요청과 결과 응답

```json
{
  "mode": "QUICK",
  "questionVersion": "quick-v1",
  "answers": [
    { "questionId": "Q01", "optionId": "Q01_D" },
    { "questionId": "Q02", "optionId": "Q02_D" }
  ]
}
```

실제 제출은 활성 세트의 모든 문항을 정확히 한 번 포함해야 한다. 응답의 `data`는 다음 형식이며 이력·최근·상세 API도 같은 결과 형식을 쓴다.

```json
{
  "success": true,
  "data": {
    "id": 41,
    "mode": "QUICK",
    "resultType": "M01",
    "tiedTypes": ["M01"],
    "questionVersion": "quick-v1",
    "scoringVersion": "score-v1",
    "completedAt": "2026-12-11T02:30:00",
    "recommendation": {
      "name": "여백 수집가",
      "description": "정돈된 동선과 비워 둔 공간에서 편안함을 느끼는 유형",
      "style": "미니멀",
      "keywords": ["숨은 수납", "직선 가구", "여백"],
      "colors": ["#F5F3EF", "#E0DDD6", "#A6A7A4", "#343434"],
      "imageUrl": "/mibt/images/M01.webp"
    }
  }
}
```

### MIBT 오류

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `400` | `MIBT_400` | 문항 누락·중복, 잘못된 선택지, 모드·버전 불일치 |
| `401` | `COMMON_401` | 비로그인·만료 세션 |
| `403` | `USER_403` | 가입 미완료 회원 |
| `403` | `MIBT_403` | 다른 사용자의 결과 상세 접근 |
| `404` | `MIBT_404` | 결과가 없거나 존재하지 않는 ID |

온보딩 건너뛰기는 `mibtOnboardingStatus=SKIPPED`만 저장하고 결과를 만들지 않는다. 완료 또는 건너뛴 사용자는 재로그인 시 강제 온보딩 대상이 아니다. 홈에서는 상태와 관계없이 재검사할 수 있다.
