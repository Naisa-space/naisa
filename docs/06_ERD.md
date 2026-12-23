# ERD와 테이블 명세

## 1. 출처와 적용 범위

Notion `나이사_ERD`와 `나이사_테이블_명세서`에서 23개 테이블, 35개 관계, 컬럼·MySQL 타입·필수/NULL·기본값·키와 제약을 확인했다. 아래는 원문을 구현 검토에 사용할 수 있도록 표로 정리한 것이다.

- 원문: [ERD & 테이블 명세서](https://quaint-talk-6c5.notion.site/4182205acd8880acac6ccd2edb32aa51)
- 상세: [나이사_ERD](https://quaint-talk-6c5.notion.site/5ec2205acd8883ffbc38810a09a0f660), [나이사_테이블_명세서](https://quaint-talk-6c5.notion.site/bc12205acd8883209ef3017185b43549)
- **중요**: 원문의 M/S/C/W는 현재 팀 MVP와 다르다. AI가 MVP로 올라왔지만 AI/MIBT 테이블은 원문 ERD에 없다. 이삿짐·견적·처분은 현재 확장 범위다.

## 2. 공통 규칙

- 단일 `id` PK는 `AUTO_INCREMENT`; FK는 참조 키와 같은 타입.
- 시간은 UTC `DATETIME(3)`, 이사일·처분일은 한국 현지 `DATE`.
- 치수와 수량은 `CHECK >= 1`; 상태·역할은 명시된 열거 코드만 허용.
- 별도 명시가 없으면 FK 물리 삭제는 `RESTRICT`; 서비스 트랜잭션에서 자식부터 처리.
- 프로젝트는 `deleted_at`으로 삭제하고 저장본·편집 이력은 라이브 데이터와 분리해 보존.
- `입력`은 DB 기본값 없이 호출자 또는 서버가 지정한다는 뜻이며, `—`는 별도 명시가 없다는 뜻이다.

### 페이지 구조에 따른 변경 예정

[워크스페이스와 페이지 결정](13_PHASE0_DECISIONS.md)을 반영하려면 아래가 필요하다. 현재 배치는 `workspace_document`에 모든 페이지를 담아 저장하고, 나머지는 해당 기능을 서버에 저장할 때 확정한다. 아래 4장의 표는 원문 기준이며 다르게 구현한 테이블에는 따로 표시했다.

| 대상 | 원문 | 필요한 변경 |
| --- | --- | --- |
| 페이지 | 없음 | `workspace_document.pages`에 저장(적용) |
| `floor_plan` | 프로젝트당 0~1개 | 페이지당 0~1개. 구조는 페이지에 두고 이미지만 `floor_plan_image`로 저장(적용) |
| `furniture_placement` | 프로젝트에 속함 | 페이지에 속함. 가구 원장 `furniture_item`은 프로젝트에 유지 |
| `edit_event` | 프로젝트 순번 | 순번은 유지하고 대상 페이지는 `delta`에 기록(적용) |
| `layout_version` | 배치 저장본 | 모든 페이지를 담고, 사용자가 붙인 이름을 기록(적용) |

## 3. 테이블 목록

| 영역 | 테이블 | 현재 범위 | 주요 책임 |
| --- | --- | --- | --- |
| 계정·워크스페이스 | `app_user`, `oauth_identity`, `mibt_result`, `move_project`, `project_member`, `project_invite_link`·`project_invite_attempt`(원문 `project_invite` 대신) | MVP | 사용자, 선호도 검사 이력, 프로젝트, 멤버와 초대 |
| 도면·가구 배치 | `file_asset`, `floor_plan`, `furniture_model`, `furniture_item`, `furniture_placement` | MVP | 파일, 평면도, 가구 원장과 실제 배치 |
| 편집·공유 | `manual_cargo`, `workspace_document`(원문에 없음), `edit_event`, `layout_version`, `share_link` | 혼합 | 편집 이력, 저장본, 공유와 수동 이삿짐 |
| 견적·매칭 | `quote_request`·`quote_request_service`(15단계 구현), `moving_company`(13단계 구현)·`partner_document`·`moving_company_region`·`moving_company_service`, `quote_offer`·`quote_offer_cost`·`quote_offer_service`·`quote_offer_revision`(16단계 구현), `quote_offer_favorite`(17단계 구현), `moving_match`·`moving_match_event`(18단계 구현), `move_condition` | 확장 | 업체 견적 요청·제안·매칭 |
| 서비스 알림 | `service_notification`(19단계 구현) | 확장 | 견적·매칭 알림과 읽음 상태 |
| 처분·사진 | `disposal_detail`, `disposal_notice`, `waste_guide`, `item_photo` | 확장 | 처분 초안·알림·안내·사진 |
| 업체 리뷰 | `company_review`(20단계 구현) | 확장 | 완료한 매칭의 리뷰·평점과 업체 답변 |
| 운영 관리 | `service_report`(21단계 구현), `admin_audit_log`(14단계 구현) | 확장 | 신고 접수·처리와 관리자 작업 기록 |

## 4. 테이블 명세

### 4.1 계정과 워크스페이스

#### `app_user` — 사용자 (원문 M)

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | `AUTO_INCREMENT` | PK | 사용자 식별자 |
| `email` | `VARCHAR(254)` | NULL | `NULL` | — | 현재는 필수 동의로 요청. 기존 NULL 레코드 호환을 위해 nullable이며 식별·병합에 사용하지 않음 |
| `display_name` | `VARCHAR(60)` | NOT NULL | 입력 | — | 참여자 표시명 |
| `signup_completed` | `BOOLEAN` | NOT NULL | `FALSE` | — | 추가 표시 이름 확인 완료 여부. 기존 회원은 마이그레이션에서 `TRUE`로 처리 |
| `role` | `VARCHAR(16)` | NOT NULL | `USER` | CHECK | 서비스 계정 역할 `USER`·`PARTNER`·`ADMIN`(V16). 기존 회원은 `USER`. `PARTNER`는 업체 가입 승인 트랜잭션에서만, `ADMIN`은 운영자가 DB에서만 지정. 워크스페이스 역할과 별개 |
| `mibt_onboarding_status` | `VARCHAR(16)` | NOT NULL | `PENDING` | — | 신규 회원 MIBT 온보딩 상태: `PENDING`, `COMPLETED`, `SKIPPED`. 기존 회원은 마이그레이션에서 `SKIPPED` |
| `latest_mibt_result_id` | `BIGINT UNSIGNED` | NULL | `NULL` | FK → `mibt_result.id` | 가장 최근에 정상 완료한 검사 결과. 건너뛰기·중간 이탈 시 유지 |
| `password_hash` | `VARCHAR(255)` | NULL | `NULL` | — | 카카오 단일 로그인 단계에서는 항상 NULL |
| `created_at` | `DATETIME(3)` | NOT NULL | 현재 시각 | — | 가입 시각 |
| `updated_at` | `DATETIME(3)` | NULL | `NULL` | — | 프로필 최종 수정 시각 |

#### `oauth_identity` — 소셜 로그인 식별자 (선택)

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | `AUTO_INCREMENT` | PK | 식별자 레코드 ID |
| `user_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `app_user.id` | 연결 사용자 |
| `provider` | `VARCHAR(12)` | NOT NULL | 입력 | UK 구성 | 현재 `KAKAO`만 사용 |
| `subject` | `VARCHAR(255)` | NOT NULL | 입력 | UK 구성 | 제공자 사용자 ID, 대소문자 구분 |
| `created_at` | `DATETIME(3)` | NOT NULL | 현재 시각 | — | 연결 시각 |
| `updated_at` | `DATETIME(3)` | NULL | `NULL` | — | 식별자 최종 수정 시각 |

제약: `UK(provider, subject)`. 신규 MySQL 테이블의 `subject`에는 대소문자 구분을 위해
`utf8mb4_bin` 정렬 규칙을 사용한다. 회원 테이블의 실행 마이그레이션은
`backend/src/main/resources/db/migration`에, H2 테스트 SQL은 `backend/src/test/resources/schema-h2.sql`에 둔다.
기존 비어 있지 않은 MySQL DB는 Flyway 버전 1을 기준점으로 등록하고 이후 마이그레이션을 자동 적용한다.
`V2__signup_completion.sql`은 기존 회원을 가입 완료로 이관하고 신규 회원의 기본값을 `FALSE`로 설정한다.

#### `auth_refresh_token` — Refresh Token 상태

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | `AUTO_INCREMENT` | PK | 토큰 상태 ID |
| `user_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `app_user.id`, INDEX 구성 | 나이사 사용자 |
| `session_id` | `CHAR(36)` | NOT NULL | 입력 | INDEX 구성 | 한 로그인에서 파생된 회전 토큰 계보 ID |
| `token_hash` | `CHAR(64)` | NOT NULL | 입력 | UK | 원문 토큰이 아닌 SHA-256 해시 |
| `expires_at` | `DATETIME(3)` | NOT NULL | 입력 | INDEX 구성 | 만료 시각(UTC) |
| `revoked_at` | `DATETIME(3)` | NULL | `NULL` | INDEX 구성 | 갱신·로그아웃으로 폐기한 시각 |
| `created_at` | `DATETIME(3)` | NOT NULL | 입력 | — | 발급 시각(UTC) |

갱신 트랜잭션은 사용한 행을 먼저 폐기하고 같은 `session_id`로 새 Refresh Token 해시를 추가한다.
로그아웃은 제시된 토큰이 이미 회전된 경우에도 같은 로그인 계보 전체를 폐기한다. 원문 Refresh Token과
JWT 서명키는 DB에 저장하지 않는다. 실행 마이그레이션은 main의 MIBT V9·V10 다음인
`V11__jwt_refresh_token.sql`이다. 공유 이력에 이미 존재하는 V9·V10 파일은 수정하지 않는다.
#### `mibt_result` — MIBT 검사 이력 (팀 MVP 추가)

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | `AUTO_INCREMENT` | PK | 검사 결과 ID |
| `user_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `app_user.id`, INDEX 구성 | 검사 사용자 |
| `mode` | `VARCHAR(10)` | NOT NULL | 입력 | — | `QUICK`, `DETAILED` |
| `result_type` | `VARCHAR(3)` | NULL | 입력 | — | 단독 대표 유형. 신규 공동 대표이면 NULL |
| `tied_types` | `VARCHAR(47)` | NOT NULL | 입력 | — | 공동 최고점 유형의 쉼표 구분 ID 목록 |
| `nearby_types` | `VARCHAR(47)` | NOT NULL | `''` | — | 최고점과 10%p 이내인 유사 유형의 쉼표 구분 ID 목록. V10에서 추가 |
| `question_version` | `VARCHAR(30)` | NOT NULL | 입력 | — | 제출한 문항 버전 |
| `scoring_version` | `VARCHAR(30)` | NOT NULL | 입력 | — | 서버 채점 버전 |
| `completed_at` | `DATETIME(3)` | NOT NULL | 입력 | INDEX 구성 | UTC 완료 시각 |

제약: `INDEX(user_id, completed_at DESC, id DESC)`. 결과 추가와 `app_user.latest_mibt_result_id`, 온보딩 상태 변경은 한 트랜잭션이다. 사용자 행을 잠근 뒤 제출을 직렬화하며, 건너뛰기는 DB 상태가 `PENDING`일 때만 조건부 갱신하고 최근 결과 참조는 변경하지 않는다. 실행 마이그레이션은 `V9__mibt_preferences.sql`, 유사 유형 필드는 `V10__mibt_nearby_types.sql`이다.

#### `move_project` — 이사 프로젝트 (원문 M)

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | `AUTO_INCREMENT` | PK | 프로젝트 ID |
| `owner_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `app_user.id`, UK 구성 | 소유자 |
| `name` | `VARCHAR(100)` | NOT NULL | 입력 | — | 프로젝트 이름 |
| `move_date` | `DATE` | NULL | `NULL` | — | 한국 현지 이사일, 선택 입력 |
| `address` | `VARCHAR(255)` | NULL | `NULL` | — | 이사할 주소, 선택 입력 |
| `create_key` | `CHAR(36)` | NOT NULL | 입력 | UK 구성 | 중복 생성 방지 키 |
| `head_seq` | `BIGINT UNSIGNED` | NOT NULL | `0` | — | 최신 편집 이벤트 순번 |
| `created_at` | `DATETIME(3)` | NOT NULL | 현재 시각 | — | 생성 시각 |
| `deleted_at` | `DATETIME(3)` | NULL | `NULL` | INDEX 구성 | 소프트 삭제 시각 |
| `updated_at` | `DATETIME(3)` | NULL | `NULL` | — | 최종 수정 시각 |

제약: `UK(owner_id, create_key)`, `INDEX(owner_id, deleted_at)`.

`V4__optional_project_details.sql`은 기존 프로젝트의 이사일은 유지하면서 이후 이사일을 선택 입력으로 바꾸고 주소 컬럼을 추가한다.

3단계 구현에서는 `move_project.id`를 1:1 워크스페이스 식별자로도 사용한다. 프로젝트 생성 트랜잭션이 곧 워크스페이스 생성 경계이므로 별도 워크스페이스 행은 만들지 않는다. 삭제는 `deleted_at`만 기록하며 연관 도면·배치 데이터의 삭제 정책이 확정될 때까지 연쇄 삭제하지 않는다. 실행 마이그레이션은 `V3__project_management.sql`이다.

#### `project_member` — 프로젝트 멤버 (원문 M)

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | PK, FK → `move_project.id` | 참여 프로젝트 |
| `user_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | PK, FK → `app_user.id` | 참여 사용자 |
| `role` | `VARCHAR(10)` | NOT NULL | 입력 | — | `EDITOR`, `VIEWER` |
| `joined_at` | `DATETIME(3)` | NOT NULL | 현재 시각 | — | 참여 시각 |

제약: 복합 PK `(project_id, user_id)`, `INDEX(user_id, project_id)`. 소유자는 이 테이블에서 제외한다.

3단계 프로젝트 관리에서 OWNER는 프로젝트 행으로만 표현하고, `EDITOR`와 `VIEWER`는 프로젝트 목록·상세 및 워크스페이스 진입 권한을 가진다. 프로젝트 메타데이터 수정·삭제는 OWNER만 가능하다.

#### `project_invite_link` — 협업자 초대 링크 (구현, 원문에 없음)

원문의 이메일 초대(`project_invite`) 대신 만들었다. 메일 발송 기능이 없고 카카오 로그인이라 이메일이 없는 회원이 많아, 링크로 초대하고 원하면 4자리 비밀번호를 건다. 규칙은 [API 명세](07_API_SPEC.md#협업자-초대참여자-계약)에 있다.

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | PK, FK → `move_project.id` | 프로젝트마다 링크 하나 |
| `code` | `CHAR(22)` | NOT NULL | 입력 | UK | 128비트 난수의 base64url. 소유자가 다시 복사할 수 있게 그대로 저장. 대소문자 구분 |
| `role` | `VARCHAR(10)` | NOT NULL | 입력 | — | 링크로 참여한 사람의 역할. `EDITOR`, `VIEWER` |
| `password_hash` | `VARCHAR(100)` | NULL | `NULL` | — | 4자리 비밀번호의 BCrypt 해시. NULL이면 링크만으로 참여 |
| `created_by` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `app_user.id` | 링크를 처음 만든 소유자 |
| `created_at` | `DATETIME(3)` | NOT NULL | 현재 시각(UTC) | — | 생성 시각 |
| `updated_at` | `DATETIME(3)` | NOT NULL | 현재 시각(UTC) | — | 설정이나 코드를 바꾼 시각 |

링크를 끄면 행을 지운다. `새 링크로 바꾸기`는 `code`만 바꾼다.

#### `project_invite_attempt` — 초대 비밀번호 시도 (구현, 원문에 없음)

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | PK 구성, FK → `move_project.id` | 대상 프로젝트 |
| `user_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | PK 구성, FK → `app_user.id` | 시도한 사람 |
| `failures` | `INT UNSIGNED` | NOT NULL | `0` | — | 15분 안의 시도 횟수. 잠글 때 0으로 되돌린다 |
| `locked_until` | `DATETIME(3)` | NULL | `NULL` | — | 잠금이 끝나는 시각(UTC) |
| `updated_at` | `DATETIME(3)` | NOT NULL | 현재 시각(UTC) | — | 마지막 시도 시각. 15분이 지나면 1부터 다시 센다 |

비밀번호가 맞으면 행을 지운다. 소유자가 비밀번호를 바꾸거나 링크를 끄면 그 프로젝트의 행을 모두 지운다.

#### `project_invite` — 프로젝트 초대 (원문 M, 만들지 않음)

이메일 초대 설계다. 위 링크 초대로 대신해 만들지 않았다.

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | `AUTO_INCREMENT` | PK | 초대 ID |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `move_project.id`, UK 구성 | 대상 프로젝트 |
| `target_email` | `VARCHAR(254)` | NOT NULL | 입력 | — | 초대 대상 이메일 |
| `role` | `VARCHAR(10)` | NOT NULL | 입력 | — | 초대 역할 |
| `state` | `VARCHAR(10)` | NOT NULL | `PENDING` | — | `PENDING`, `ACCEPTED`, `REVOKED`, `EXPIRED` |
| `open_email` | `VARCHAR(254)` | NULL | `NULL` | UK 구성 | PENDING이면 대상 이메일, 아니면 NULL |
| `token_hash` | `BINARY(32)` | NOT NULL | 입력 | UK | 초대 토큰 해시 |
| `token_cipher` | `VARBINARY(512)` | NULL | `NULL` | — | 암호화된 토큰 |
| `expires_at` | `DATETIME(3)` | NOT NULL | 입력 | — | 만료 시각 |
| `created_at` | `DATETIME(3)` | NOT NULL | 현재 시각 | — | 생성 시각 |

제약: `UK(project_id, open_email)`.

### 4.2 도면과 가구 배치

#### `file_asset` — 업로드한 파일 (구현)

파일 내용은 저장소에 있고 여기에는 위치와 검증 정보만 둔다. 지금은 평면도 이미지만 쓴다.

| 컬럼 | 타입 | NULL | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | PK | `AUTO_INCREMENT` |
| `storage_type` | `VARCHAR(10)` | NOT NULL | UK 구성 | 지금은 `LOCAL`(서버 디스크)만 쓴다 |
| `object_key` | `VARCHAR(500)` | NOT NULL | UK 구성 | 저장소 안 위치. 서버가 `floor-plans/{프로젝트 ID}/{UUID}.{png|jpg}`로 만든다 |
| `mime_type` | `VARCHAR(100)` | NOT NULL | — | 파일 내용으로 판단한 형식 |
| `size_bytes` | `BIGINT UNSIGNED` | NOT NULL | — | 바이트 수 |
| `file_hash` | `BINARY(32)` | NOT NULL | — | SHA-256. 같은 ID로 다시 올린 내용 비교와 `ETag`에 쓴다 |
| `created_at` | `DATETIME(3)` | NOT NULL | — | 저장 시각(UTC) |

제약: `UK(storage_type, object_key)`. 원문과 같다.

#### `floor_plan_image` — 평면도 이미지 (구현, 원문 `floor_plan` 대신)

원문 `floor_plan`은 프로젝트당 평면도 하나와 구조 JSON을 둔다. 지금은 페이지마다 평면도가 있고 크기·구조는 공동 편집 배치(`workspace_document.pages`)에 저장하므로, 페이지가 가리키는 이미지 ID와 파일만 잇는다. 지금 페이지와 남은 버전 기록이 모두 가리키지 않고 올린 지 24시간이 지난 이미지는 매일 정리하며, 이때 `file_asset` 행과 파일도 함께 지운다.

| 컬럼 | 타입 | NULL | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | PK 구성, FK → `move_project.id` | 대상 프로젝트 |
| `image_id` | `CHAR(36)` | NOT NULL | PK 구성 | 페이지의 `floorPlan.imageId`(화면이 만든 UUID, 소문자) |
| `file_asset_id` | `BIGINT UNSIGNED` | NOT NULL | UK, FK → `file_asset.id` | 이미지 파일 |
| `width` | `INT UNSIGNED` | NOT NULL | — | 이미지 가로(px) |
| `height` | `INT UNSIGNED` | NOT NULL | — | 이미지 세로(px) |
| `uploaded_by` | `BIGINT UNSIGNED` | NOT NULL | FK → `app_user.id` | 올린 사람 |
| `created_at` | `DATETIME(3)` | NOT NULL | — | 올린 시각(UTC). 같은 이미지를 다시 올리면 그 시각으로 바꿔 정리 유예를 새로 센다 |

제약: `PK(project_id, image_id)`, `UK(file_asset_id)`.

#### `furniture_scan` — 사진 가구 분석 작업 (구현, 원문에 없음, #112)

사진 한 장에서 가구 사양을 읽는 비동기 작업이다. 원본 사진과 줄인 사진은 저장하지 않고, 다시 인코딩한 사진의 해시와 결과(사양 JSON)만 남긴다. 같은 해시·프롬프트 버전의 `DONE` 결과는 AI를 부르지 않고 재사용한다. 규칙은 [API 명세](07_API_SPEC.md)에 있다.

| 컬럼 | 타입 | NULL | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | PK, AUTO_INCREMENT | 작업 ID |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | FK → `move_project.id` | 요청한 프로젝트. 조회 권한을 이 프로젝트 참여자로 정한다 |
| `requested_by` | `BIGINT UNSIGNED` | NOT NULL | FK → `app_user.id` | 요청한 사람. 24시간 한도를 사람마다 센다 |
| `image_hash` | `BINARY(32)` | NOT NULL | — | 긴 변 512px로 다시 인코딩한 JPEG의 SHA-256 |
| `prompt_version` | `SMALLINT UNSIGNED` | NOT NULL | — | 지시문 버전. 바뀌면 예전 결과를 재사용하지 않는다 |
| `status` | `VARCHAR(12)` | NOT NULL | — | `PENDING`·`PROCESSING`·`DONE`·`FAILED` |
| `spec` | `VARCHAR(1000)` | NULL | — | `DONE`일 때 사양 JSON |
| `error_message` | `VARCHAR(200)` | NULL | — | `FAILED`일 때 사용자에게 보일 문장 |
| `cached` | `BOOLEAN` | NOT NULL | — | 재사용한 결과면 TRUE. 한도에 세지 않는다 |
| `attempts` | `TINYINT UNSIGNED` | NOT NULL | — | AI에 물은 횟수(다시 묻기 포함) |
| `input_tokens`·`output_tokens` | `INT UNSIGNED` | NULL | — | 모든 회차를 더한 토큰. 비용 기록 |
| `latency_ms` | `INT UNSIGNED` | NULL | — | 처리 시작부터 끝까지 |
| `created_at`·`updated_at` | `DATETIME(3)` | NOT NULL | — | UTC. `updated_at`으로 멈춘 작업을 찾는다 |

색인: `(image_hash, prompt_version, status)` 재사용, `(requested_by, created_at)` 한도, `(status, updated_at)` 정리.

#### `floor_plan_scan` — 평면도 인식 작업 (구현, 원문에 없음, #122)

평면도 이미지에서 방·문·창과 축척 기준선을 읽는 비동기 작업이다(V39). 컬럼·색인·상태 규칙은 `furniture_scan`과 같고 다음만 다르다. 원본 이미지와 사용자가 덧붙인 요청(`hint`)은 저장하지 않는다.

| 컬럼 | 타입 | NULL | 설명·제약 |
| --- | --- | --- | --- |
| `image_hash` | `BINARY(32)` | NOT NULL | 긴 변 1024px로 다시 인코딩한 JPEG의 SHA-256 |
| `layout` | `TEXT` | NULL | `DONE`일 때 구조 JSON(이미지 기준 0~1000 좌표). 방 20개·문창 200개까지라 `VARCHAR`가 아닌 `TEXT`다 |

"다시 인식"한 작업도 같은 해시로 남는다. 이후 같은 이미지의 첫 요청은 가장 최근 `DONE` 결과를 재사용한다.

#### `file_asset` — 파일 메타데이터 (원문 M)

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | `AUTO_INCREMENT` | PK | 파일 ID |
| `storage_type` | `VARCHAR(10)` | NOT NULL | 입력 | UK 구성 | `S3`, `LOCAL` |
| `object_key` | `VARCHAR(500)` | NOT NULL | 입력 | UK 구성 | 저장소 객체 키 |
| `mime_type` | `VARCHAR(100)` | NOT NULL | 입력 | — | MIME 타입 |
| `size_bytes` | `BIGINT UNSIGNED` | NOT NULL | 입력 | — | 파일 크기(byte) |
| `file_hash` | `BINARY(32)` | NOT NULL | 입력 | — | 파일 해시 |
| `created_at` | `DATETIME(3)` | NOT NULL | 현재 시각 | — | 업로드 시각 |

제약: `UK(storage_type, object_key)`.

#### `floor_plan` — 프로젝트 평면도 (원문 M)

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | PK, FK → `move_project.id` | 프로젝트당 현재 평면도 1개 |
| `image_asset_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `file_asset.id` | 원본 평면도 이미지 |
| `calibration` | `JSON` | NULL | `NULL` | — | 픽셀·실제 길이 보정 정보 |
| `structure` | `JSON` | NOT NULL | 입력 | — | 초기 빈 walls/openings/rooms 포함 |
| `row_version` | `BIGINT UNSIGNED` | NOT NULL | `1` | — | 낙관적 잠금 버전 |

원문 업로드 형식 제안: PNG/JPEG, 최대 10MB.

#### `furniture_model` — 공용 가구 모델 (원문 M)

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | `AUTO_INCREMENT` | PK | 모델 ID |
| `name` | `VARCHAR(80)` | NOT NULL | 입력 | INDEX 구성 | 모델 이름 |
| `category` | `VARCHAR(40)` | NOT NULL | 입력 | INDEX 구성 | 가구 분류 |
| `model_asset_id` | `BIGINT UNSIGNED` | NULL | `NULL` | FK → `file_asset.id` | 3D 모델 파일 |
| `preview_asset_id` | `BIGINT UNSIGNED` | NULL | `NULL` | FK → `file_asset.id` | 미리보기 파일 |
| `width_mm` | `INT UNSIGNED` | NOT NULL | 입력 | — | 가로, `CHECK >= 1` |
| `depth_mm` | `INT UNSIGNED` | NOT NULL | 입력 | — | 깊이, `CHECK >= 1` |
| `height_mm` | `INT UNSIGNED` | NOT NULL | 입력 | — | 높이, `CHECK >= 1` |

제약: `INDEX(category, name)`.

#### `furniture_item` — 프로젝트 보유 가구 (원문 M)

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | `AUTO_INCREMENT` | PK, UK 구성 | 가구 ID |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `move_project.id`, UK·INDEX 구성 | 소속 프로젝트 |
| `model_id` | `BIGINT UNSIGNED` | NULL | `NULL` | FK → `furniture_model.id` | 공용 모델, 직접 등록이면 NULL |
| `name` | `VARCHAR(80)` | NOT NULL | 입력 | — | 가구 이름 |
| `category` | `VARCHAR(40)` | NOT NULL | 입력 | — | 가구 분류 |
| `width_mm` | `INT UNSIGNED` | NOT NULL | 입력 | — | 가로, `CHECK >= 1` |
| `depth_mm` | `INT UNSIGNED` | NOT NULL | 입력 | — | 깊이, `CHECK >= 1` |
| `height_mm` | `INT UNSIGNED` | NOT NULL | 입력 | — | 높이, `CHECK >= 1` |
| `quantity` | `INT UNSIGNED` | NOT NULL | 입력 | — | 수량, `CHECK >= 1` |
| `item_status` | `VARCHAR(12)` | NOT NULL | 입력 | INDEX 구성 | `OWNED`, `PLANNED`, `DISPOSAL` |
| `is_moving` | `BOOLEAN` | NOT NULL | `FALSE` | INDEX 구성 | 이삿짐 포함 여부 |
| `row_version` | `BIGINT UNSIGNED` | NOT NULL | `1` | — | 낙관적 잠금 버전 |
| `create_key` | `CHAR(36)` | NOT NULL | 입력 | UK 구성 | 중복 생성 방지 키 |
| `copy_slot` | `INT UNSIGNED` | NOT NULL | `0` | UK 구성 | 복제 슬롯 |

제약: `UK(project_id, id)`, `UK(project_id, create_key, copy_slot)`, `INDEX(project_id, item_status, is_moving)`, `CHECK(is_moving = 0 OR item_status = 'OWNED')`.

#### `furniture_placement` — 실제 가구 배치 (원문 M)

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | `AUTO_INCREMENT` | PK | 배치 ID |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `move_project.id`, 복합 FK·UK·INDEX 구성 | 소속 프로젝트 |
| `item_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | 복합 FK → `furniture_item(project_id, id)` | 배치 가구 |
| `room_key` | `VARCHAR(64)` | NULL | `NULL` | INDEX 구성 | 방 식별 키 |
| `label_no` | `INT UNSIGNED` | NOT NULL | 입력 | UK 구성 | 프로젝트 내 표시 번호 |
| `x_mm` | `INT` | NOT NULL | 입력 | — | X 좌표(mm) |
| `z_mm` | `INT` | NOT NULL | 입력 | — | Z 좌표(mm) |
| `yaw_deg` | `DECIMAL(6,2)` | NOT NULL | `0` | — | 회전각, `0 <= 값 < 360` |
| `row_version` | `BIGINT UNSIGNED` | NOT NULL | `1` | — | 낙관적 잠금 버전 |

제약: `FK(project_id, item_id) → furniture_item(project_id, id)`, `UK(project_id, label_no)`, `INDEX(project_id, room_key)`.

### 4.3 이삿짐·편집·공유

#### `moving_item` — 프로젝트 이삿짐 목록 (12단계 확장)

| 컬럼 | 규칙 |
| --- | --- |
| `id` | PK |
| `project_id` | `move_project.id` FK |
| `source_type` | `OWNED_FURNITURE / MANUAL` |
| `source_furniture_id` | 자동 품목의 워크스페이스 가구 ID, 프로젝트 안에서 UNIQUE. 수동 품목은 NULL |
| `source_furniture_kind` | 자동 품목의 원본 가구 종류 |
| `item_kind` | `FURNITURE / BOX / OTHER` |
| `name` | 표시 이름, 1~100자 |
| `room_id`, `room_name` | 방 스냅샷. 방을 확인할 수 없으면 NULL(미분류) |
| `quantity` | 양의 정수 |
| `width_mm`, `depth_mm`, `height_mm` | 선택 치수, 양수 DECIMAL(12,3), 단위 mm |
| `included` | 이사 대상 포함 여부 |
| `created_by` | 생성 사용자 FK |
| `created_at`, `updated_at` | UTC 시각 |
| `deleted_at` | 삭제 시각. 자동 품목의 재생성 방지 tombstone 포함 |

- 현재 구현에는 별도 `furniture_item` 원장이 없으므로 `workspace_document.pages[].furniture[]`의 가구 ID를 보유 실물 ID로 사용한다. 같은 ID가 여러 페이지에 있으면 한 번만 가져오고, 같은 모델이라도 ID가 다르면 각각 가져온다.
- 자동 품목을 삭제하면 행을 tombstone으로 남긴다. 이후 가져오기를 다시 실행해도 같은 원본 ID는 복원하지 않는다.

#### `manual_cargo` — 직접 입력 이삿짐 (원문 M, 현재 확장)

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | `AUTO_INCREMENT` | PK | 이삿짐 ID |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `move_project.id`, UK·INDEX 구성 | 소속 프로젝트 |
| `name` | `VARCHAR(80)` | NOT NULL | 입력 | — | 품목명 |
| `category` | `VARCHAR(40)` | NOT NULL | 입력 | — | 품목 분류 |
| `quantity` | `INT UNSIGNED` | NOT NULL | 입력 | — | 수량, `CHECK >= 1` |
| `room_key` | `VARCHAR(64)` | NULL | `NULL` | INDEX 구성 | 출발 방 식별 키 |
| `width_mm` | `INT UNSIGNED` | NULL | `NULL` | — | 가로 |
| `depth_mm` | `INT UNSIGNED` | NULL | `NULL` | — | 깊이 |
| `height_mm` | `INT UNSIGNED` | NULL | `NULL` | — | 높이 |
| `create_key` | `CHAR(36)` | NOT NULL | 입력 | UK 구성 | 중복 생성 방지 키 |

제약: `UK(project_id, create_key)`, `INDEX(project_id, room_key)`. 세 치수가 모두 있어야 부피를 계산한다.

#### `workspace_document` — 워크스페이스의 현재 배치 (구현, 원문에 없음)

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | PK, FK → `move_project.id` | 대상 프로젝트 |
| `seq` | `BIGINT UNSIGNED` | NOT NULL | 입력 | — | 마지막으로 반영한 편집 순번 |
| `pages` | `MEDIUMTEXT` | NOT NULL | 입력 | — | 모든 페이지의 JSON |
| `updated_at` | `DATETIME(3)` | NOT NULL | 입력 | — | 마지막 편집 시각 |

처음 연결할 때 빈 페이지 하나로 만든다. 편집할 때 이 행을 잠가 순서를 정한다. 원문의 `move_project.head_seq` 대신 `seq`를 쓴다.
방(`pages[].rooms[]`)은 선택 필드 `outlets[]`(`wall` north·east·south·west, `offset` mm, 방마다 30개 이하)로 콘센트 위치를 둔다(#106). 문·창(`openings`)과 따로 두어 벽 구멍·문 앞 검사·AI 공간 데이터에 영향을 주지 않는다. 열 추가는 없다.

방(`pages[].rooms[]`)의 선택 필드 `type`(20자 이하)은 원래 공간 종류(방·욕실·주방 등)다(#131). 평면도 인식이 이름에서 번호를 뗀 값으로 넣고, 이름을 처음 바꿀 때 원래 이름의 종류를 남긴다. 화면은 이름 옆에 종류를 항상 흐리게 보여 주고, AI 공간 데이터에도 넘긴다. 열 추가는 없다.

문·창(`pages[].rooms[].openings[]`)의 문은 선택 필드 `hinge`(start·end, 경첩이 `offset` 쪽 끝인지 반대 끝인지)와 `swing`(in·out, 방 안쪽·벽 바깥쪽)으로 열리는 방향을 둔다(#127). 없으면 start·in이다. 문이 열리는 자리(문 폭 정사각형)는 `swing`에 따라 방 안 또는 벽 너머에 두고, 화면과 서버(PlacementRules)가 같은 규칙으로 검사한다. 업체 견적 배치·공개 공유·AI 공간 데이터에도 함께 넘긴다. 열 추가는 없다.

문 종류는 선택 필드 `doorType`이다(#190): `swing` 여닫이(기본, 없으면 이것), `double` 양여닫이, `sliding` 미닫이(슬라이드, `hinge` 쪽으로 밀려 열림), `folding` 접이문, `open` 문 없는 출입구. 문이 열리는 자리는 벽을 따라 문 폭, 벽에서 여닫이는 문 폭·양여닫이와 접이문은 절반 깊이를 쓰고, 미닫이와 출입구는 자리를 막지 않는다. 방의 선택 필드 `openTo`(방 ID 목록, 최대 100개)는 벽 없이 이어진 옆방이다(#190). ㄱ자·+자 거실처럼 한 공간을 사각형 여러 개로 나눈 경우에 쓰고, 한쪽 방에만 적혀 있어도 이어진 것으로 본다. 맞닿은(벽 두께 두 배 안) 구간에는 2D·3D 벽을 그리지 않고, 이어진 방들과 그 사이 벽 자리를 합친 영역 안의 가구는 경계를 걸쳐도 방 안으로 본다. 맞닿지 않은 방을 적으면 무시한다. 열 추가는 없다.

페이지의 `north`는 선택 값으로, 도면 위쪽에서 시계 방향으로 잰 실제 북쪽 각도(0 이상 360 미만, 도)다. 채광 보기가 해 방향을 도면에 맞출 때 쓴다(#110). 없으면 도면 위쪽을 북쪽으로 본다. 공개 공유와 업체 견적 배치에는 넣지 않는다.

가구의 `tone`은 선택 값으로, 사진으로 넣은 가구의 실물 색 단계다(`furniture_scan`의 `spec.tone`과 같은 12가지). 있으면 3D가 보유 상태 색 대신 이 색으로 칠한다(#112).

#### `edit_event` — 편집 이벤트 (구현)

다시 보낸 편집을 한 번만 반영하기 위한 기록이다. 행은 30일 동안 남기고 매일 새벽 4시에 지운다. `delta`는 프로젝트마다 최근 1,000개만 남긴다. 실행 취소는 화면이 반대 편집을 보내는 방식이라 서버에 `UNDO` 같은 종류를 따로 두지 않는다.

| 컬럼 | 타입 | NULL | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | PK | `AUTO_INCREMENT` |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | FK → `move_project.id`, UK 구성 | 대상 프로젝트 |
| `seq` | `BIGINT UNSIGNED` | NOT NULL | UK 구성 | 프로젝트 내 순번 |
| `command_id` | `CHAR(36)` | NOT NULL | UK 구성 | 화면이 만든 편집 ID(`eventId`) |
| `actor_id` | `BIGINT UNSIGNED` | NOT NULL | FK → `app_user.id` | 편집한 사용자 |
| `delta` | `MEDIUMTEXT` | NULL | — | [공동 편집 계약](07_API_SPEC.md)의 `operations` JSON. 오래된 편집은 비운다 |
| `created_at` | `DATETIME(3)` | NOT NULL | INDEX | 저장 시각 |

제약: `UK(project_id, seq)`, `UK(project_id, command_id)`.

#### `edit_event` — 편집 이벤트 (원문 M)

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | `AUTO_INCREMENT` | PK | 이벤트 ID |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `move_project.id`, UK·INDEX 구성 | 대상 프로젝트 |
| `seq` | `BIGINT UNSIGNED` | NOT NULL | 입력 | UK 구성 | 프로젝트 내 순번 |
| `command` | `CHAR(36)` | NOT NULL | 입력 | UK 구성 후보 | 명령 ID. 제약 설명에는 `command_id`로 표기 |
| `actor_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `app_user.id` | 실행 사용자 |
| `operation` | `VARCHAR(24)` | NOT NULL | 입력 | — | `CREATE`, `UPDATE`, `DELETE`, `UNDO`, `REDO` |
| `target_type` | `VARCHAR(24)` | NOT NULL | 입력 | INDEX 구성 | 대상 유형 |
| `target_key` | `VARCHAR(64)` | NOT NULL | 입력 | INDEX 구성 | 대상 키 |
| `result_version` | `BIGINT UNSIGNED` | NOT NULL | 입력 | — | 변경 후 버전 |
| `delta` | `JSON` | NOT NULL | 입력 | — | 변경 전후 데이터 |
| `reverses_id` | `BIGINT UNSIGNED` | NULL | `NULL` | FK → `edit_event.id` | 되돌리는 원 이벤트 |
| `created_at` | `DATETIME(3)` | NOT NULL | 현재 시각 | INDEX 구성 | 생성 시각 |

제약: `UK(project_id, seq)`, 원문 설명의 `UK(project_id, command_id)`. `command`와 `command_id` 명칭은 확정이 필요하며 역참조는 동일 프로젝트여야 한다.

#### `layout_version` — 버전 기록 (구현)

워크스페이스의 그 시점 모든 페이지를 고정한 버전이다. 화면이 보낸 값이 아니라 서버의 `workspace_document`를 복사한다. 만든 뒤에는 바꾸지 않는다. 자동 버전은 프로젝트마다 최근 30개만 남기고, 이름 붙인 버전은 지우지 않되 100개까지만 만든다. 규칙은 [버전 기록 계약](07_API_SPEC.md)에 있다.

| 컬럼 | 타입 | NULL | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | PK, 복합 UK 구성 | `AUTO_INCREMENT` |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | FK → `move_project.id`, UK 구성 | 대상 프로젝트 |
| `version_no` | `INT UNSIGNED` | NOT NULL | UK 구성 | 프로젝트 내 번호. 1부터 늘고 지운 번호를 다시 쓰지 않는다 |
| `name` | `VARCHAR(40)` | NULL | — | 사용자가 붙인 이름. `NULL`이면 자동 버전 |
| `through_seq` | `BIGINT UNSIGNED` | NOT NULL | — | 반영된 마지막 편집 순번(`workspace_document.seq`) |
| `saved_by` | `BIGINT UNSIGNED` | NOT NULL | FK → `app_user.id` | 저장한 사람. 자동 버전은 버전을 남기게 한 편집·요청을 보낸 사람 |
| `page_count` | `INT UNSIGNED` | NOT NULL | — | 페이지 수. 목록에서 `pages`를 읽지 않으려고 둔다 |
| `pages` | `MEDIUMTEXT` | NOT NULL | — | `workspace_document.pages`와 같은 JSON |
| `created_at` | `DATETIME(3)` | NOT NULL | — | 저장 시각(UTC) |

제약: `UK(project_id, version_no)`, `UK(project_id, id)`.

원문과 다른 점:

- 원문의 `UK(project_id, through_seq)`는 두지 않았다. 같은 순번에서 자동 버전과 이름 붙인 버전을 함께 남길 수 있다.
- 원문의 `scene JSON`은 `pages MEDIUMTEXT`다. 페이지 구조가 원문 장면(`scene`)과 다르고, `workspace_document`와 같은 형식으로 그대로 복사한다.
- 이름(`name`)과 페이지 수(`page_count`)를 더했다.
- `share_link`의 복합 FK가 가리킬 수 있도록 `UK(project_id, id)`를 두었다. 공유 링크가 생기면 공유한 자동 버전은 30개 정리에서 빼야 한다.

#### `layout_version` — 배치 저장본 (원문 M)

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | `AUTO_INCREMENT` | PK, 복합 FK 대상 | 저장본 ID |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `move_project.id`, UK 구성 | 대상 프로젝트 |
| `version_no` | `INT UNSIGNED` | NOT NULL | 입력 | UK 구성 | 프로젝트 내 버전 번호 |
| `through_seq` | `BIGINT UNSIGNED` | NOT NULL | 입력 | UK 구성 | 포함한 마지막 이벤트 순번 |
| `saved_by` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `app_user.id` | 저장 사용자 |
| `scene` | `JSON` | NOT NULL | 입력 | — | 저장 시점 전체 장면 |
| `created_at` | `DATETIME(3)` | NOT NULL | 현재 시각 | — | 생성 시각 |

제약: `UK(project_id, version_no)`, `UK(project_id, through_seq)`. 생성 뒤에는 변경하지 않는다.

#### `share_link` — 배치 공유 링크 (원문 M)

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | `AUTO_INCREMENT` | PK | 공유 링크 ID |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `move_project.id`, 복합 FK·INDEX 구성 | 대상 프로젝트 |
| `version_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | 복합 FK → `layout_version(project_id, id)` | 공개할 저장본 |
| `created_by` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `app_user.id` | 발급한 워크스페이스 소유자 |
| `token_hash` | `CHAR(64)` ASCII·binary collation | NOT NULL | 입력 | UK | 공유 토큰 원문이 아닌 SHA-256 16진 해시 |
| `expires_at` | `DATETIME(3)` | NOT NULL | 입력 | — | 만료 시각 |
| `revoked_at` | `DATETIME(3)` | NULL | `NULL` | INDEX 구성 | 회수 시각 |
| `created_at` | `DATETIME(3)` | NOT NULL | 현재 시각 | — | 생성 시각 |

제약: `FK(project_id, version_id) → layout_version(project_id, id)`, `FK(created_by) → app_user(id)`, `UK(token_hash)`, `INDEX(project_id, revoked_at)`. 실행 마이그레이션은 `V14__layout_share.sql`이다. 공유 링크가 한 번이라도 가리킨 자동 버전은 링크가 폐기·만료된 뒤에도 무결성과 감사 이력을 위해 자동 버전 30개 정리 대상에서 제외한다.

### 4.4 업체 견적과 매칭 (확장)

#### `moving_company` — 이사업체와 가입 신청 (13단계 구현, V17)

원문은 `manager_id`, `name`, `active`만 둔다. 가입 신청·심사와 상태 분리를 위해 아래처럼 늘렸다. `active`는 `service_status`로 대체했다.

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | `AUTO_INCREMENT` | PK | 업체 ID |
| `manager_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | UK, FK → `app_user.id` | 업체를 관리하는 회원. 회원당 신청·업체 1건 |
| `name` | `VARCHAR(100)` | NOT NULL | 입력 | — | 업체명 |
| `business_number` | `CHAR(10)` | NULL | `NULL` | UK | 사업자등록번호 숫자 10자리(검증번호 확인). 전체 업체에서 유일 |
| `representative_name` | `VARCHAR(50)` | NULL | `NULL` | — | 대표자명 |
| `phone` | `VARCHAR(20)` | NULL | `NULL` | — | 업체 연락처(숫자·하이픈) |
| `business_address` | `VARCHAR(255)` | NULL | `NULL` | — | 사업장 주소 |
| `introduction` | `VARCHAR(1000)` | NULL | `NULL` | — | 업체 소개 |
| `approval_status` | `VARCHAR(16)` | NOT NULL | `DRAFT` | CHECK, INDEX 구성 | `DRAFT`·`PENDING`·`APPROVED`·`REJECTED` |
| `business_status` | `VARCHAR(16)` | NOT NULL | `OPEN` | CHECK | 업체가 바꾸는 영업 상태 `OPEN`·`PAUSED` |
| `service_status` | `VARCHAR(16)` | NOT NULL | `ACTIVE` | CHECK | 관리자가 바꾸는 서비스 이용 상태 `ACTIVE`·`SUSPENDED`(원문 업체 가입 상태 `SUSPENDED`) |
| `rejection_reason` | `VARCHAR(500)` | NULL | `NULL` | — | 마지막 반려 사유. 승인하면 비움 |
| `service_status_reason` | `VARCHAR(500)` | NULL | `NULL` | — | 이용 정지 사유 |
| `submitted_at` | `DATETIME(3)` | NULL | `NULL` | INDEX 구성 | 마지막 제출 시각(UTC) |
| `reviewed_at`, `reviewed_by` | `DATETIME(3)`, `BIGINT UNSIGNED` | NULL | `NULL` | FK → `app_user.id` | 마지막 심사 시각·관리자 |
| `created_at`, `updated_at` | `DATETIME(3)` | NOT NULL | 입력 | — | UTC |

제약: `UK(manager_id)`, `UK(business_number)`, `INDEX(approval_status, submitted_at, id)`.

#### `partner_document` — 업체 증빙 파일 (13단계 구현)

| 컬럼 | 규칙 |
| --- | --- |
| `id` | PK |
| `company_id` | FK → `moving_company.id` |
| `document_type` | `BUSINESS_REGISTRATION`(사업자등록증)·`OTHER` |
| `file_asset_id` | FK → `file_asset.id`, UNIQUE. 저장 위치 `partner-documents/{업체 ID}/{UUID}.{pdf|jpg|png}` |
| `original_name` | 업로드한 파일 이름(경로 제거, 255자) |
| `uploaded_by` | FK → `app_user.id` |
| `created_at`, `deleted_at` | 삭제는 소프트 삭제. 파일 내용은 감사용으로 남긴다 |

#### `moving_company_region`, `moving_company_service` — 서비스 지역·제공 서비스 (13단계 구현)

`PK(company_id, region_code)`, `PK(company_id, service_code)`. 지역 코드는 시·도 17곳(`SEOUL`…`JEJU`), 서비스 코드는 이사 유형 `HOME`·`ONE_ROOM`·`OFFICE`·`STORAGE`·`LONG_DISTANCE`와 부가 서비스 `FULL_PACKING`·`SEMI_PACKING`·`GENERAL`·`FURNITURE_ASSEMBLY`·`APPLIANCE_INSTALL`·`LADDER_TRUCK`·`CLEANING`·`WASTE_DISPOSAL`이다. 값 목록은 서버 enum이 기준이다.

#### `partner_review_event` — 업체 가입 검토 이력 (14단계 구현, V18)

| 컬럼 | 규칙 |
| --- | --- |
| `id` | PK |
| `company_id` | FK → `moving_company.id`, `INDEX(company_id, id)` |
| `event_type` | `SUBMITTED`·`APPROVED`·`REJECTED` |
| `actor_id` | FK → `app_user.id`. 제출은 신청자, 승인·반려는 관리자 |
| `reason` | 반려 사유(500자) |
| `created_at` | UTC. 추가만 하고 고치거나 지우지 않는다 |

#### `admin_audit_log` — 관리자 작업 감사 로그 (14단계 구현, V19)

| 컬럼 | 규칙 |
| --- | --- |
| `id` | PK |
| `admin_id` | FK → `app_user.id`, 처리 관리자 |
| `action` | `PARTNER_APPROVE`·`PARTNER_REJECT`·`PARTNER_SUSPEND`·`PARTNER_RESUME`·`REPORT_RESOLVE`·`REPORT_DISMISS`(21단계, V35)·`REVIEW_HIDE`(21단계, V36) |
| `target_type`, `target_id`, `target_user_id` | 대상(`PARTNER_COMPANY`·`REPORT`·`REVIEW`, 업체·신고·리뷰 ID, 업체 관리 회원·신고된 회원·작성자 ID) |
| `before_state`, `after_state` | 변경 전후 승인·이용·신고 처리 상태, 리뷰 공개 여부(`VISIBLE`·`HIDDEN`) |
| `before_role`, `after_role` | 대상 회원의 변경 전후 서비스 역할 |
| `reason` | 반려·정지·신고 처리·리뷰 숨김 사유 |
| `created_at` | UTC. `INDEX(target_type, target_id, id)`, `INDEX(created_at, id)` |

증빙 파일 내용·저장 위치·토큰은 기록하지 않는다. 상태 변경과 같은 트랜잭션에서 추가만 한다.

#### `move_condition` — 이사 조건

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | PK, FK → `move_project.id` | 대상 프로젝트 |
| `from_address` | `VARCHAR(255)` | NULL | `NULL` | — | 출발지 주소 |
| `to_address` | `VARCHAR(255)` | NULL | `NULL` | — | 도착지 주소 |
| `from_floor` | `SMALLINT` | NULL | `NULL` | — | 출발지 층 |
| `to_floor` | `SMALLINT` | NULL | `NULL` | — | 도착지 층 |
| `from_elevator` | `BOOLEAN` | NULL | `NULL` | — | 출발지 승강기 여부 |
| `to_elevator` | `BOOLEAN` | NULL | `NULL` | — | 도착지 승강기 여부 |

견적 발송 직전에 주소·층·승강기·이사일을 검증한다.

#### `quote_request` — 견적 요청 (15단계 구현, V20)

원문의 `brief JSON` 대신 조건을 열로 두고, 게시 시점 이삿짐은 `inventory_snapshot`(JSON), 배치도는 `layout_version_id`(고정 저장 버전)로 남긴다. 게시 뒤에는 조건·첨부를 바꾸지 않는다. 원문 `move_condition`의 주소·층·승강기는 이 표의 출발지·도착지 열로 옮겼다.

| 컬럼 | 규칙 |
| --- | --- |
| `id` | PK |
| `project_id` | FK → `move_project.id`. `UK(project_id, create_key)` |
| `created_by` | FK → `app_user.id` |
| `create_key` | UUID. 작성 시작·재요청 중복 방지 |
| `status` | `DRAFT`·`OPEN`·`CLOSED`·`MATCHED`(18단계)·`CANCELLED`. 프로젝트마다 `DRAFT`·`OPEN`은 하나(서비스에서 프로젝트 행 잠금) |
| `previous_request_id` | 재요청의 이전 요청. FK → `quote_request.id` |
| `from_*`, `to_*` | `postal_code CHAR(5)`, `address(255)`, `address_detail(100)`, `region(16, 시·도 코드)`, `floor SMALLINT(-5~99, 0 제외)`, `elevator BOOLEAN`, `parking(AVAILABLE·LIMITED·UNAVAILABLE)` |
| `move_date` | KST 날짜 |
| `preferred_time` | `MORNING`·`AFTERNOON`·`FLEXIBLE` |
| `move_type` | 13단계 이사 유형 코드 |
| `include_inventory`, `attach_layout` | 첨부 여부 |
| `memo` | 요청 사항(1000자) |
| `inventory_snapshot` | 게시 시점 이삿짐 고정본(이사 대상 품목·치수·수량·미산정·집계) JSON |
| `layout_version_id` | 게시 시 만든 이름 붙인 저장 버전. FK → `layout_version.id` |
| `published_at`, `closes_at` | 게시·마감 시각(UTC). 마감 = min(게시+72h, 이사 전날 18:00 KST) |
| `cancelled_at`, `cancel_reason` | 취소 |
| `created_at`, `updated_at` | UTC |

인덱스: `(project_id, status, id)`, `(status, from_region, closes_at)`.

#### `quote_request_service` — 요청 부가 서비스 (15단계 구현)

`PK(request_id, service_code)`. 코드는 13단계 `MovingServiceType`의 `SERVICE_OPTION`.

#### `quote_offer` — 업체 견적 제안 (16단계 구현, V21)

원문의 `state` 중 `RECEIVED`(아직 내지 않음)는 행을 만들지 않고, `CLOSED`(모집 종료)는 견적 요청의 상태로 본다. 원문의 `included_services`·`extra_terms` TEXT는 비교할 수 있게 `quote_offer_service`·`quote_offer_cost` 행으로 나눴다.

| 컬럼 | 규칙 |
| --- | --- |
| `id` | PK |
| `request_id`, `company_id` | FK → `quote_request.id`, `moving_company.id`. **`UK(request_id, company_id)`**: 요청 하나에 업체마다 견적 하나 |
| `submit_key` | 제출 요청 UUID. 같은 키 재시도 구분 |
| `status` | `SUBMITTED`·`MATCHED`·`CLOSED`(18단계, 매칭 확정·마감)·`WITHDRAWN`. 만료는 저장하지 않고 `valid_until`로 계산 |
| `revision` | 1부터. 수정·철회마다 1씩 오른다 |
| `base_won`, `total_won` | 기본 비용과 확정 총액(원). `total_won = base_won + DETAIL 합 + FIXED_EXTRA 합`. 서버가 계산해 저장 |
| `vehicle_size`, `vehicle_count`, `crew_count` | 차량 규모 코드, 차량 대수, 작업 인원 |
| `valid_until` | 견적 유효기간의 마지막 순간(KST 날짜 23:59:59를 UTC로 저장). 요청의 `closes_at`과 별개 |
| `submitted_by`, `submitted_at`, `updated_at` | 제출 회원, 첫 제출·마지막 변경 시각(UTC) |
| `withdrawn_at`, `withdraw_reason` | 철회 |

인덱스: `(company_id, submitted_at)`(V37). 외래키 인덱스에 `status`를 넣으면 상태 변경이 업체 행을 잠가 매칭 수락과 교착이 되므로 넣지 않는다. 확인 제약: `base_won > 0`, `total_won >= base_won`.

#### `quote_offer_cost` — 견적 비용 항목 (16단계 구현)

`PK(offer_id, kind, sort_order)`. `kind`는 `DETAIL`(상세 항목)·`FIXED_EXTRA`(확정 추가 비용)·`CONDITIONAL`(조건부 추가 비용), `name(50)`, `amount_won > 0`, `condition_text(200)`는 `CONDITIONAL`에서 필수다. `CONDITIONAL`은 총액에 넣지 않는다.

#### `quote_offer_service` — 견적에 포함된 서비스 (16단계 구현)

`PK(offer_id, service_code)`. 코드는 13단계 `MovingServiceType`의 `SERVICE_OPTION`.

#### `quote_offer_revision` — 견적 변경 이력 (16단계 구현, V22)

`PK(offer_id, revision)`. `change_type`(`SUBMITTED`·`UPDATED`·`WITHDRAWN`), 그때의 `total_won`과 내용 전체 `content`(JSON), `changed_by` FK → `app_user.id`, `created_at`(UTC). 추가만 하고 고치거나 지우지 않는다.

#### `quote_offer_favorite` — 관심 견적 (17단계 구현, V23)

`PK(offer_id, user_id)`. FK → `quote_offer.id`, `app_user.id`, `created_at`(UTC). 요청을 볼 수 있는 참여자마다 따로 표시한다. 해제하면 행을 지운다.

#### `moving_match` — 업체 매칭 (18단계 구현, V24·V25·V27·V28)

원문에 이사 진행 상태(`IN_PROGRESS`)와 선택 조건 고정본·취소 요청 결과·연락처를 더했다. 업체는 `quote_offer.company_id`로 정해져 따로 저장하지 않는다.

| 컬럼 | 타입 | NULL | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | PK | 매칭 ID |
| `project_id` | `BIGINT UNSIGNED` | NOT NULL | FK → `move_project.id` | 대상 프로젝트 |
| `request_id` | `BIGINT UNSIGNED` | NOT NULL | FK → `quote_request.id` | 선택 요청. 고정 배치도·이삿짐은 이 요청의 것을 쓴다 |
| `offer_id` | `BIGINT UNSIGNED` | NOT NULL | FK → `quote_offer.id` | 선택 견적 |
| `offer_revision`·`offer_total_won`·`offer_valid_until`·`offer_content` | `INT`·`BIGINT`·`DATETIME(3)`·`MEDIUMTEXT` | NOT NULL | — | 선택할 때 고정한 견적 버전·확정 총액·유효기간(UTC)·내용 전체(JSON, `quote_offer_revision.content`와 같은 형식) |
| `select_key` | `CHAR(36)` | NOT NULL | UK 구성 | 선택 중복 방지 키(UUID) |
| `state` | `VARCHAR(16)` | NOT NULL | CHECK | `PENDING`·`CONFIRMED`·`CANCEL_PENDING`·`IN_PROGRESS`·`COMPLETED`·`REJECTED`·`CANCELLED`·`EXPIRED` |
| `occupied_project_id` | `BIGINT UNSIGNED` | NULL | UK | `state`로 계산하는 생성 열(STORED). 진행 중·완료면 `project_id`, 그 외 NULL |
| `selected_by`·`selected_at` | `BIGINT UNSIGNED`·`DATETIME(3)` | NOT NULL | FK → `app_user.id` | 선택한 회원·시각 |
| `contact_name`·`contact_phone` | `VARCHAR(50)`·`VARCHAR(20)` | NULL | — | 요청자 연락처. 완료 없이 끝나면 지운다 |
| `confirmed_at`·`started_at`·`completed_at`·`closed_at` | `DATETIME(3)` | NULL | — | 확정·이사 시작·완료·종료 시각(UTC) |
| `cancel_requested_side`·`cancel_requested_by`·`cancel_requested_at`·`cancel_reason` | `VARCHAR(12)`·`BIGINT UNSIGNED`·`DATETIME(3)`·`VARCHAR(255)` | NULL | FK → `app_user.id` | 마지막 취소 요청(`REQUESTER`·`COMPANY`) |
| `cancel_approved_by`·`cancel_rejected_at` | `BIGINT UNSIGNED`·`DATETIME(3)` | NULL | FK → `app_user.id` | 취소 요청의 결과 |
| `close_reason`·`reject_reason` | `VARCHAR(24)`·`VARCHAR(255)` | NULL | — | 완료 없이 끝난 이유, 업체가 적은 거절 사유 |
| `updated_at` | `DATETIME(3)` | NOT NULL | — | 마지막 변경(UTC) |

제약: `UK(occupied_project_id)`로 프로젝트당 진행 중이거나 완료한 매칭을 1건으로 제한하고, `UK(request_id, select_key)`로 선택 재시도를 하나로 만든다. `INDEX(project_id, id)`(V38, `quote_offer`와 같은 이유로 `state` 제외), `INDEX(offer_id, state)`, `INDEX(state, id)`.

#### `moving_match_event` — 매칭 변경 이력 (18단계 구현, V24)

`id` PK, `match_id` FK → `moving_match.id`, `type`(선택·동작·자동 종료 이유), 바뀐 뒤의 `state`, `actor_side`, `actor_id` FK → `app_user.id`(자동 만료면 둘 다 NULL), `reason`, `created_at`(UTC). 추가만 하고 고치거나 지우지 않는다.

V26에서 `quote_request.status`에 `MATCHED`, `quote_offer.status`에 `MATCHED`·`CLOSED`를 더했다.

#### `company_review` — 이사업체 리뷰 (20단계 구현, V30·V31·V32, 숨김 V36)

원문에 없는 테이블이다. 이사를 마친(`COMPLETED`) 매칭마다 한 건이며, 지우면 행을 없애 같은 매칭에 다시 쓸 수 있다.

| 컬럼 | 타입 | NULL | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | PK | 리뷰 ID |
| `match_id` | `BIGINT UNSIGNED` | NOT NULL | UK, FK → `moving_match.id` | 이사를 마친 매칭. UK가 동시 작성을 하나로 만든다 |
| `company_id` | `BIGINT UNSIGNED` | NOT NULL | FK → `moving_company.id` | 리뷰를 받은 업체. 매칭의 업체를 옮겨 적는다(목록·집계용) |
| `author_id` | `BIGINT UNSIGNED` | NOT NULL | FK → `app_user.id` | 작성한 요청자(프로젝트 소유자) |
| `rating` | `TINYINT` | NOT NULL | CHECK | 서비스 평점. 1~5 정수(V31) |
| `content` | `VARCHAR(1000)` | NOT NULL | — | 서식 없는 본문 |
| `answer`·`answered_by` | `VARCHAR(1000)`·`BIGINT UNSIGNED` | NULL | FK → `app_user.id` | 업체 답변과 마지막으로 답한 업체 회원(V32) |
| `answered_at`·`answer_updated_at` | `DATETIME(3)` | NULL | — | 처음 답한 시각, 답변을 고친 시각(UTC) |
| `created_at`·`updated_at` | `DATETIME(3)` | NOT NULL·NULL | — | 작성·마지막 수정 시각(UTC). 고친 적 없으면 NULL |
| `hidden_at`·`hidden_by`·`hidden_reason` | `DATETIME(3)`·`BIGINT UNSIGNED`·`VARCHAR(500)` | NULL | FK → `app_user.id` | 관리자가 숨긴 시각(UTC)·관리자·사유(21단계, V36). 숨겨도 행을 지우지 않으며 공개 조회와 집계에서 뺀다 |

제약: `UK(match_id)`, `INDEX(company_id, id)`.

### 4.5 처분과 사진 (확장)

#### `disposal_detail` — 처분 상세

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `item_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | PK, FK → `furniture_item.id` | 처분할 가구 |
| `condition_note` | `TEXT` | NULL | `NULL` | — | 상태 설명 |
| `draft_title` | `VARCHAR(120)` | NULL | `NULL` | — | 판매 글 제목 초안 |
| `draft_body` | `TEXT` | NULL | `NULL` | — | 판매 글 본문 초안 |
| `planned_date` | `DATE` | NULL | `NULL` | — | 처분 예정일 |

#### `disposal_notice` — 처분 알림

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `item_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | PK, FK → `furniture_item.id` | 대상 가구 |
| `notice_date` | `DATE` | NOT NULL | 입력 | PK | 알림 날짜 |
| `created_at` | `DATETIME(3)` | NOT NULL | 현재 시각 | — | 생성 시각 |
| `cancelled_at` | `DATETIME(3)` | NULL | `NULL` | — | 무효화 시각 |

제약: 복합 PK `(item_id, notice_date)`. 일정 변경 시 기존 알림을 무효화한다.

#### `waste_guide` — 지자체 폐기 안내

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | `AUTO_INCREMENT` | PK | 안내 ID |
| `district_code` | `VARCHAR(12)` | NOT NULL | 입력 | UK 구성 | 행정구역 코드 |
| `category` | `VARCHAR(40)` | NOT NULL | 입력 | UK 구성 | 공통 안내는 `ALL` |
| `guide_url` | `VARCHAR(1024)` | NOT NULL | 입력 | — | 안내 원문 URL |
| `source_name` | `VARCHAR(100)` | NOT NULL | 입력 | — | 출처 기관명 |
| `verified_on` | `DATE` | NOT NULL | 입력 | — | 최종 확인일 |

제약: `UK(district_code, category)`. 프로젝트 FK가 없는 운영 데이터다.

#### `item_photo` — 가구 사진

| 컬럼 | 타입 | NULL | 기본값 | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | `AUTO_INCREMENT` | PK | 사진 ID |
| `item_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `furniture_item.id`, INDEX 구성 | 대상 가구 |
| `asset_id` | `BIGINT UNSIGNED` | NOT NULL | 입력 | FK → `file_asset.id` | 사진 파일 |
| `purpose` | `VARCHAR(8)` | NOT NULL | 입력 | INDEX 구성 | `SALE`, `BEFORE`, `AFTER` |
| `pair_key` | `CHAR(36)` | NULL | `NULL` | INDEX 구성 | 전후 사진 연결 키 |
| `view_note` | `VARCHAR(160)` | NULL | `NULL` | — | 촬영 방향·설명 |
| `taken_at` | `DATETIME(3)` | NULL | `NULL` | — | 촬영 시각 |
| `uploaded_at` | `DATETIME(3)` | NOT NULL | 현재 시각 | INDEX 구성 | 업로드 시각 |

제약: `INDEX(item_id, pair_key, purpose, uploaded_at)`. `BEFORE`와 `AFTER`에는 `pair_key`가 필수다.

### 4.6 남이사 AI 챗봇

`ai_conversation`은 프로젝트와 대화 소유자를 참조한다. `ai_message`는 `request_id`와 역할의 복합 유일 제약으로
동일 요청의 질문·답변 중복을 막고, AI 답변의 `reply_to_message_id`가 해당 사용자 질문을 참조한다. 사용자 질문은
`PROCESSING`, `COMPLETED`, `FAILED` 상태를 가지며 완료된 AI 답변만 저장한다. 실행 마이그레이션은
`V12__ai_chat.sql`과 후속 무결성 마이그레이션 `V13__ai_request_integrity.sql`이다.

| 컬럼 | 설명 |
| --- | --- |
| `ai_message.request_id` | 클라이언트 생성 UUID. `(conversation_id, request_id, role)` 유일 |
| `ai_message.reply_to_message_id` | AI 답변이 응답한 USER 메시지 ID |
| `ai_message.status` | `PROCESSING`, `COMPLETED`, `FAILED` |

### 4.6.1 풍수 지식 임베딩 (#150, V42)

#### `knowledge_embedding` — 지식 문서 조각의 임베딩 캐시

지식 문서(`backend/src/main/resources/knowledge`, 원본 `docs/rag/knowledge`)를 `## ` 단위로 나눈 조각의 임베딩을 저장해 서버를
다시 켜도 임베딩 API를 다시 부르지 않는다. 문서 자체는 DB가 아니라 jar 안의 Markdown이 원본이다.

| 컬럼 | 타입 | 설명 |
| --- | --- | --- |
| `content_hash` | `CHAR(64)` PK | `문서 제목 > 섹션\n본문`의 SHA-256. 글이 바뀌면 새 행이 생긴다 |
| `model` | `VARCHAR(64)` PK | 임베딩 모델(기본 `text-embedding-3-small`). 모델이 바뀌면 다시 만든다 |
| `dimensions` | `SMALLINT UNSIGNED` | 벡터 차원(1536) |
| `vector` | `MEDIUMTEXT` | float32 리틀 엔디언 바이트의 Base64(약 8KB) |
| `created_at` | `DATETIME(3)` | 저장 시각 |

- 저장은 `INSERT IGNORE`로 한다. 서버 여러 대가 같은 조각을 동시에 저장해도 한 행만 남고 실패하지 않는다.
- 문서가 바뀌어 쓰지 않게 된 행은 지우지 않는다(조각 86개 × 약 8KB 수준이라 정리보다 단순함을 택함).

### 4.7 서비스 알림 (확장)

#### `service_notification` — 견적·매칭 알림 (19단계 구현, V29)

원문에 없는 테이블이다. 수신자마다 한 행을 저장하고, 실시간 전송에 실패해도 목록에서 다시 볼 수 있다.

| 컬럼 | 타입 | NULL | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | PK | 알림 ID. 목록 순서이자 화면의 중복 제거 기준 |
| `recipient_id` | `BIGINT UNSIGNED` | NOT NULL | FK → `app_user.id`(CASCADE) | 받는 회원 |
| `type` | `VARCHAR(32)` | NOT NULL | UK 구성 | 알림 종류([API 명세](07_API_SPEC.md#19단계-견적매칭-알림-계약-확장)) |
| `event_key` | `VARCHAR(80)` | NOT NULL | UK 구성 | 사건·상태 변경 식별자. 예: `match-event:57` |
| `body` | `VARCHAR(255)` | NOT NULL | — | 보낸 시점의 본문. 연락처·주소를 담지 않는다 |
| `screen` | `VARCHAR(24)` | NOT NULL | — | 이동할 화면 |
| `project_id`·`request_id`·`offer_id`·`match_id` | `BIGINT UNSIGNED` | NULL | — | 이동에 쓰는 ID. 참고 값이라 FK가 없고, 업체 알림에는 `project_id`를 담지 않는다 |
| `created_at`·`read_at` | `DATETIME(3)` | NOT NULL·NULL | INDEX 구성 | 생성·읽은 시각(UTC). 읽지 않았으면 NULL |

제약: `UK(recipient_id, type, event_key)`로 같은 사건의 알림을 수신자마다 한 번만 저장한다. `INDEX(recipient_id, id)`, `INDEX(recipient_id, read_at)`. 같은 마이그레이션에서 만료 견적을 찾는 `quote_offer`의 `INDEX(status, valid_until)`을 더했다.

### 4.8 운영 관리 (확장)

#### `service_report` — 회원·이사업체·리뷰 신고 (21단계 구현, V34)

원문에 없는 테이블이다. 처리한 신고도 지우지 않는다.

| 컬럼 | 타입 | NULL | 키·참조 | 설명·제약 |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NOT NULL | PK | 신고 ID |
| `reporter_id` | `BIGINT UNSIGNED` | NOT NULL | FK → `app_user.id` | 신고한 회원. 인증 정보에서 정한다 |
| `target_type`·`target_id` | `VARCHAR(16)`·`BIGINT UNSIGNED` | NOT NULL | CHECK, INDEX 구성 | `MEMBER`(회원 ID)·`COMPANY`(업체 ID)·`REVIEW`(리뷰 ID). 리뷰는 작성자가 지울 수 있어 FK가 없다 |
| `target_user_id` | `BIGINT UNSIGNED` | NOT NULL | FK → `app_user.id` | 신고된 회원(업체면 관리 회원, 리뷰면 작성자) |
| `match_id` | `BIGINT UNSIGNED` | NULL | FK → `moving_match.id` | 회원 신고의 근거가 된 매칭 |
| `target_snapshot` | `VARCHAR(1000)` | NULL | — | 신고한 순간의 리뷰 본문. 리뷰를 고치거나 지워도 남는다 |
| `reason`·`detail` | `VARCHAR(24)`·`VARCHAR(1000)` | NOT NULL·NULL | — | 신고 사유 코드와 내용. `OTHER`면 내용 필수 |
| `status` | `VARCHAR(16)` | NOT NULL | CHECK, INDEX 구성 | `RECEIVED`·`RESOLVED`·`DISMISSED` |
| `handled_by`·`handle_reason`·`handled_at` | `BIGINT UNSIGNED`·`VARCHAR(500)`·`DATETIME(3)` | NULL | FK → `app_user.id` | 처리한 관리자·사유·시각(UTC). 처리한 신고에는 모두 있어야 한다(CHECK) |
| `created_at` | `DATETIME(3)` | NOT NULL | — | 접수 시각(UTC) |
| `open_key` | `VARCHAR(64)` | NULL | UK | 생성 열(STORED). 접수 상태면 `신고자:종류:대상`, 처리하면 NULL |

제약: `UK(open_key)`로 같은 회원이 같은 대상에 낸 접수 상태 신고를 하나로 막는다. `INDEX(status, id)`, `INDEX(target_type, target_id, id)`.

## 5. JSON 계약

- `floor_plan.calibration`: `aPx[x,y], bPx[x,y], realMm`; `mm/px = realMm / pixelDistance`.
- `floor_plan.structure`: `schemaVersion`, walls, rooms(방향 있는 닫힌 wall 경계), openings. 좌표는 화면 왼쪽 위 원점, +X 오른쪽, +Z 아래, 3D +Y 높이, 단위 mm. 문 기본 개방각 90°.
- `workspace_document.pages[]`: 페이지마다 선택 필드 `north`(실제 북쪽 각도 0 이상 360 미만), `note`(페이지 메모 1,500자 이하, AI 추천안의 요약·이유, #150)가 있다. 서버는 `PageContent`로 검사하고 모르는 필드는 거절한다.
- `layout_version.scene`: plan/calibration/rooms/walls/openings/items/placements/manualCargo/assets의 고정본. 공개 응답에서 이메일·주소·원본 object key 제외.
- `edit_event.delta`(원문): `schemaVersion, changes[{type,id,before,after,baseVersion,resultVersion}]`.
- `quote_request.brief`: 이사일, 출발/도착 조건, cargoRows, knownVolumeM3, unknownRowCount의 발송 당시 고정본.

## 6. 관계와 도메인 경계

`move_project`가 회원/멤버·평면도·가구 원장/배치·편집 이벤트·저장본/공유 링크의 중심이다. 견적·처분은 확장 도메인으로 분리한다. Backend에서는 다른 도메인의 Repository를 직접 참조하지 않고 공개 Service로 접근한다.

## 7. 확인 필요

- AI 대화의 운영 보존 기간과 사용자 삭제 시 정리 정책은 확정이 필요하다.
- 회원 인증은 카카오 OAuth2 뒤 나이사 JWT를 사용한다. 이메일은 회원 식별이나 병합에 사용하지 않는다.
- 운영 마이그레이션 도구와 MySQL 버전, JSON 인덱싱, 삭제/보존 기간을 확정해야 한다.

# 시연 로그인 추가 결정

Notion OAuth 원문과 별도로 팀 요청에 따라 `V40__demo_login.sql`에서 `app_user.demo_login_id`
(`VARCHAR(60) NULL`, UNIQUE)를 추가한다. 카카오 계정은 NULL이며 이메일로 시연 계정을 연결하지 않는다.
시연 비밀번호는 기존 `password_hash`에 BCrypt 해시만 저장한다. 역할은 기존 `role`을 사용한다.
시연 계정은 가입 완료·MIBT 건너뜀 상태로 초기화하며 두 업체는 기존 업체·지역·서비스 테이블을 사용한다.
새 칼럼은 모든 환경에서 마이그레이션하지만 데이터 초기화는 명시적으로 활성화한 로컬·시연 환경에 한정한다.

# 아이디·비밀번호 계정 (#169, V43)

`V43__local_account.sql`에서 `app_user.login_id`(`VARCHAR(20) NULL`, UNIQUE `uk_app_user_login_id`)를 추가한다.
아이디로 가입한 계정만 값을 가지며 카카오·시연 계정은 NULL이다. 비밀번호는 기존 `password_hash`에 BCrypt 해시로 저장한다.
가입 시 `display_name`은 아이디로 정하고 `signup_completed`는 TRUE, `mibt_onboarding_status`는 기본값 `PENDING`이다.
아이디는 `demo_login_id`와도 겹치지 않게 서비스에서 확인한다.

# 방문자 통계 (#177, V44)

`V44__visit_stats.sql`에서 세 테이블을 추가한다. 다른 테이블과 FK로 잇지 않는다. 방문자 키(`user:<회원 번호>` 또는 `anon:<브라우저 UUID>`)는 SHA-256 해시(`CHAR(64)`)만 저장한다.

| 테이블 | 키 | 내용 |
| --- | --- | --- |
| `site_visitor` | `visitor_hash` | 처음 온 한국 날짜 `first_visit_date`(인덱스). 누적 방문자 수를 센다 |
| `site_visit` | (`visit_date`, `visitor_hash`) | 날짜별 방문 한 번, 회원 여부 `member`. 90일이 지나면 지운다 |
| `daily_visit_stat` | `stat_date` | 하루가 끝난 뒤 저장한 방문자·회원 방문자·신규·누적 방문자·가입·누적 회원 수. 지우지 않는다 |

집계는 한국 시간 0시 5분에 전날을 다시 세어 저장하고(같은 날짜는 한 줄), 최근 7일 중 빠진 날을 채운다. 가입·누적 회원 수는 `app_user.created_at`(UTC)을 한국 날짜 경계로 바꿔 센다.


# 문의·피드백 (#181, V45)

`V45__inquiry.sql`에서 `inquiry`를 추가한다. 로그인하지 않아도 보낼 수 있어 `user_id`는 비울 수 있다.

| 컬럼 | 타입 | 내용 |
| --- | --- | --- |
| `id` | BIGINT UNSIGNED PK | 문의 번호 |
| `user_id` | BIGINT UNSIGNED NULL FK → `app_user` (ON DELETE SET NULL) | 보낸 회원. 비회원이면 NULL |
| `category` | VARCHAR(16) CHECK | `QUESTION`·`BUG`·`SUGGESTION`·`OTHER` |
| `title` / `content` | VARCHAR(100) / VARCHAR(2000) | 제목·내용 |
| `email` | VARCHAR(254) NULL | 답변 받을 이메일(선택) |
| `client_hash` | CHAR(64) | `user:<회원 번호>` 또는 `ip:<IP>`의 SHA-256. 1시간 5건 제한을 셀 때만 쓴다. (`client_hash`, `created_at`) 인덱스 |
| `status` | VARCHAR(16) CHECK, 기본 `RECEIVED` | `RECEIVED`·`RESOLVED`. (`status`, `id`) 인덱스 |
| `admin_memo` | VARCHAR(500) NULL | 관리자만 보는 메모 |
| `handled_by` / `handled_at` | BIGINT UNSIGNED NULL FK → `app_user` / DATETIME(3) NULL | 처리 완료한 관리자와 시각(UTC). 다시 접수로 돌리면 비운다 |
| `created_at` | DATETIME(3) | 접수 시각(UTC) |

## MIBT v2 스냅샷 확장 (V41)

실행 마이그레이션은 `V41__mibt_v2_snapshots.sql`이다. V9·V10 및 과거 결과 행을 수정하지 않는다.

| `mibt_result` 추가 컬럼 | 타입·기본값 | 의미 |
| --- | --- | --- |
| `test_version` | INT NOT NULL DEFAULT 1 | 간편 1, 신규 정밀 2. 과거 결과는 1 유지 |
| `type_version` | VARCHAR(30) NOT NULL DEFAULT 'mibt-types-v1' | 추천 카탈로그 식별자 |
| `scores_json` | TEXT NULL | 서버에서 계산한 유형별 0~100점 일치도. 과거 데이터는 NULL로 유지 |

`result_type`을 NULL 허용으로 확장한다. 신규 공동 대표는 `tied_types`에 전체 ID를 저장하고 단일 대표는 지정하지 않는다. 과거 result_type은 그대로 보존한다.

`project_mibt_preference`는 `project_id BIGINT UNSIGNED PK/FK → move_project`, `result_id BIGINT UNSIGNED FK → mibt_result`, `applied_by BIGINT UNSIGNED FK → app_user`, `applied_at DATETIME(3)` NOT NULL로 구성된다. 프로젝트·결과 삭제 시 연결만 CASCADE 삭제한다. 소유자만 본인 결과를 적용하며 조회는 프로젝트 구성원에게 허용한다. 재검사·적용은 기존 결과와 workspace_document를 수정하지 않는다.

문항·유형·가중치 자체는 기존과 같이 서버 classpath JSON으로 읽는다. DB seed·중복 등록 경로는 추가하지 않는다.


## 문의 첨부 (#189, V47)

팀 요청으로 `inquiry.workspace_id BIGINT UNSIGNED NULL`을 추가한다. 삭제된 워크스페이스 연결을 구분하기 위한 참고 ID라 FK를 두지 않는다. 조회 때 활성 프로젝트를 다시 확인하며 기존 문의는 NULL이다.

`inquiry_photo`는 `id BIGINT UNSIGNED PK AUTO_INCREMENT`, `inquiry_id BIGINT UNSIGNED NOT NULL FK → inquiry.id ON DELETE CASCADE`, `object_key VARCHAR(255) NOT NULL UNIQUE`로 구성한다. 저장소는 기존 FileStorage를 재사용하고 내용은 메타데이터를 제거한 JPEG다. 원본 파일명과 공개 URL은 저장하지 않는다. 작성자와 현재 ADMIN만 조회한다. 문의 트랜잭션 롤백 시 파일도 정리한다.

## 회원탈퇴 (V48, 팀 요청)

`app_user.withdrawn_at DATETIME(3) NULL`을 추가한다. NULL이면 활성 계정, UTC 시각이 있으면 탈퇴 계정이다. 회원 행·인증 식별자·연관 데이터의 연쇄 삭제는 하지 않는다. 기존 FK와 소유권·이력 참조를 보존한다. `auth_refresh_token.revoked_at`으로 전 기기의 갱신 토큰을 폐기하며 탈퇴와 갱신은 계정 행 잠금으로 직렬화한다.

사용자 확인 기준은 **계정 비활성화·관련 데이터 보존, 진행 중 거래 시 차단**이다. 보존 기간·워크스페이스 소유권 이전·문의 사진 등 최종 삭제/익명화·재가입은 미정이며 자동 정리하지 않는다.
