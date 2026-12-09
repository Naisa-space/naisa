# BE 컨벤션

> 코드 스타일·Git 규칙은 [Git 컨벤션](./git-convention.md)을 따르고, 여기엔 BE만의 약속만 적어요.

**스택**: Java 21 · Spring Boot 4.2 · Spring Security + OAuth2 Client · Spring Data JPA · MySQL · springdoc(Swagger) · Lombok
**구조**: 도메인 기반 계층형 아키텍처 (도메인별 패키지 + Controller → Service → Repository)

## 실행

```bash
cd backend
docker compose up -d     # 로컬 MySQL (직접 설치한 MySQL을 써도 OK)
# src/main/resources/application-secret.yml.example → application-secret.yml 복사 후 값 채우기
./gradlew bootRun        # http://localhost:8080   Swagger: /swagger-ui.html
./gradlew build          # 커밋 전 (테스트는 H2 인메모리 DB로 돌아서 MySQL 없이도 통과)
```

- JDK 21이 없어도 Gradle이 알아서 받아요 (toolchain)
- 프로필: 기본 `local`, 테스트 `test`

## 패키지 구조

```
com.naisa
├── domain/
│   ├── user/        # 회원 · 인증(OAuth2)
│   ├── workspace/   # 워크스페이스 · 멤버 초대 · 권한(공동 편집)
│   ├── layout/      # 평면도 · 가구 배치(2D/3D) · 버전 관리
│   ├── moving/      # 이삿짐 목록
│   ├── quote/       # 견적 요청 · 비교
│   ├── disposal/    # 처분 목록 (판매 · 배출)
│   └── chat/        # 남이사 챗봇 (AI)
└── global/          # 도메인과 무관한 공통
    ├── config/      # Security, Swagger, JPA 설정
    ├── exception/   # ErrorCode, BusinessException, GlobalExceptionHandler
    ├── response/    # ApiResponse (공통 응답 형식)
    └── entity/      # BaseTimeEntity (생성·수정 시각)
```

각 도메인 내부 (예: `user`) — 필요한 것만 만들기

```
domain/user/
├── controller/   # UserController          API 엔드포인트
├── service/      # UserService             비즈니스 로직 · 트랜잭션
├── repository/   # UserRepository          JpaRepository 상속
├── entity/       # User                    JPA Entity (BaseTimeEntity 상속)
└── dto/          # UserResponse, SignUpRequest ...
```

**호출 방향은 한쪽으로만**: `Controller → Service → Repository → Entity`

## 약속

### 계층

- Controller는 요청 검증(`@Valid`)과 응답 변환만. 로직은 Service로
- Controller는 Repository를 직접 부르지 않기 (항상 Service 거쳐서)
- `@Transactional`은 Service에 (조회는 `@Transactional(readOnly = true)`)
- Entity는 `@Setter` 금지. 상태 변경은 의미 있는 메서드로 (`quote.accept()`, `workspace.rename(name)`)
- 외부 API(OAuth, LLM, S3 등) 호출 코드는 해당 도메인 안 `client/` 또는 `global/` 아래에 따로

### 도메인 간 참조

- 다른 도메인 기능이 필요하면 **그 도메인의 Service를 호출**. 남의 Repository 직접 X
- 도메인끼리 순환 참조(A ↔ B) 만들지 않기

### API · 공통

- URL은 `/api` + 복수형 명사, 소문자-하이픈 (예: `GET /api/users/{id}`, `POST /api/moving-items`)
- 응답은 `ApiResponse`로 통일. 실패는 `BusinessException(ErrorCode)`를 던지면 끝
  ```json
  { "success": true,  "data": { "id": 1 } }
  { "success": false, "error": { "code": "COMMON_404", "message": "대상을 찾을 수 없습니다." } }
  ```
- Entity를 그대로 반환하지 말고 Response DTO(record)로 감싸기
- 비밀 설정은 `application-secret.yml` (커밋 X), 키 이름만 적은 `.example` 파일 공유
- DB 스키마가 바뀌면 ERD 페이지부터 수정하고 작업
- API가 바뀌면 API 명세서 수정 + FE에 공유 (Swagger `/swagger-ui.html`에서 바로 테스트 가능)

## 용어집

코드·API·화면에서 같은 개념은 같은 이름으로 써요. 새 개념이 생기면 여기에 추가.

| 한글 | 코드 | 설명 |
| --- | --- | --- |
| 회원 | User | 서비스 사용자 |
| 워크스페이스 | Workspace | 한 번의 이사를 위한 공유 공간 |
| 멤버 | Member | 워크스페이스에 초대된 사용자 (권한 포함) |
| 평면도 | FloorPlan | 새 집 도면 |
| 배치 | Layout | 평면도 위 가구 배치 (버전 관리) |
| 가구 | Furniture | 배치되는 가구 |
| 이삿짐 | MovingItem | 옮길 물건 (품목·수량·부피) |
| 견적 | Quote | 업체별 이사 견적 |
| 처분 | Disposal | 판매·배출할 물건 |
