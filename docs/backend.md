# BE 컨벤션

> 코드 스타일·Git 규칙은 [Git 컨벤션](./git-convention.md)을 따르고, 여기엔 BE만의 약속만 적어요.

**스택**: Java 21 · Spring Boot 4.2 · Spring Security + OAuth2 Client · Spring Data JPA · MySQL · springdoc(Swagger) · Lombok
**구조**: 헥사고날 아키텍처(Ports & Adapters) + 경량 DDD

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

도메인(Bounded Context)별로 나누고, 그 안을 헥사고날 레이어로 나눠요.

```
com.naisa
├── user/        # 회원 · 인증(OAuth2)
├── workspace/   # 워크스페이스 · 멤버 초대 · 권한(공동 편집)
├── layout/      # 평면도 · 가구 배치(2D/3D) · 버전 관리
├── moving/      # 이삿짐 목록
├── quote/       # 견적 요청 · 비교
├── disposal/    # 처분 목록 (판매 · 배출)
├── chat/        # 남이사 챗봇 (AI)
└── global/      # 도메인과 무관한 공통
    ├── config/      # Security, Swagger, JPA 설정
    ├── error/       # ErrorCode, BusinessException, GlobalExceptionHandler
    ├── response/    # ApiResponse (공통 응답 형식)
    └── persistence/ # BaseTimeEntity
```

각 도메인 내부 (예: `user`)

```
user/
├── domain/                  # ① 순수 도메인: User, Email(VO), 비즈니스 규칙
├── application/
│   ├── port/in/             # ② UseCase 인터페이스 + Command   (RegisterUserUseCase)
│   ├── port/out/            # ③ 밖으로 나가는 인터페이스        (LoadUserPort, SaveUserPort)
│   └── service/             # ④ UseCase 구현                    (UserService)
└── adapter/
    ├── in/web/              # ⑤ Controller + Request/Response DTO
    └── out/persistence/     # ⑥ JpaEntity, JpaRepository, PersistenceAdapter (③ 구현)
```

**의존 방향은 안쪽으로만**: `adapter → application → domain`

```
Controller → UseCase(in port) → Service → Domain
                                   ↓
                          out port (interface)
                                   ↑ 구현
                        PersistenceAdapter → JpaRepository
```

## 약속

### 헥사고날

- `domain`은 Spring·JPA 같은 프레임워크를 import 하지 않아요 (순수 Java, Lombok 정도는 OK)
- JPA `@Entity`는 `adapter/out/persistence`에만. 도메인 모델 ↔ JpaEntity 변환은 어댑터에서
- Controller는 UseCase **인터페이스**만 의존 (Service 구현체 직접 X)
- Service는 out port **인터페이스**만 의존 (JpaRepository 직접 X)
- 외부 API(OAuth, LLM, S3 등)도 out port + adapter로 (`adapter/out/external`)
- 필요한 레이어만 만들기. 단순 조회는 port 하나로 합쳐도 OK

### 경량 DDD

- 비즈니스 규칙은 Service가 아니라 **도메인 객체 메서드**에 (`quote.accept()`, `workspace.invite(member)`)
- 다른 도메인은 **ID로만 참조** (`workspace`가 `User` 객체를 들고 있지 않고 `userId`를 가짐)
- 다른 도메인의 기능이 필요하면 그 도메인의 in port(UseCase)를 호출. 남의 repository 직접 X
- 같은 개념은 같은 이름으로 — 아래 용어집에 추가하고 코드·API·화면에서 똑같이 쓰기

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

## 용어집 (Ubiquitous Language)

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
