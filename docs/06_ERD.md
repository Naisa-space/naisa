# ERD와 테이블 명세

## 1. 출처와 적용 범위

Notion `나이사_ERD`와 `나이사_테이블_명세서`에서 23개 테이블, 35개 관계, 컬럼·MySQL 타입·필수/NULL·기본값·키와 제약을 확인했다. 아래는 원문을 구현 검토에 쓸 수 있게 압축한 것이다.

- 원문: [ERD & 테이블 명세서](https://quaint-talk-6c5.notion.site/4182205acd8880acac6ccd2edb32aa51)
- 상세: [나이사_ERD](https://quaint-talk-6c5.notion.site/5ec2205acd8883ffbc38810a09a0f660), [나이사_테이블_명세서](https://quaint-talk-6c5.notion.site/bc12205acd8883209ef3017185b43549)
- **중요**: 원문의 M/S/C/W는 현재 팀 MVP와 다르다. AI가 MVP로 올라왔지만 AI/MIBT 테이블은 원문 ERD에 없다. 이삿짐·견적·처분은 현재 확장 범위다.

## 2. 공통 규칙

- 단일 `id` PK는 `AUTO_INCREMENT`; FK는 참조 키와 같은 타입.
- 시간은 UTC `DATETIME(3)`, 이사일·처분일은 한국 현지 `DATE`.
- 치수와 수량은 `CHECK >= 1`; 상태·역할은 열거 코드만 허용.
- 별도 명시가 없으면 FK 물리 삭제는 `RESTRICT`; 서비스 트랜잭션에서 자식부터 처리.
- 프로젝트는 `deleted_at`으로 삭제하고 저장본·편집 이력은 라이브 데이터와 분리해 보존.
- 아래 `입력`은 DB 기본값 없이 호출자/서버가 지정한다는 뜻이다.

## 3. 테이블과 컬럼

### 3.1 계정과 워크스페이스

**`app_user` (M)**

| 컬럼 | 타입 | NULL/기본값 | 키·설명 |
| --- | --- | --- | --- |
| id | BIGINT UNSIGNED | NOT NULL / AUTO_INCREMENT | PK |
| email | VARCHAR(254) | NOT NULL / 입력 | UK, trim+lower 정규화 |
| display_name | VARCHAR(60) | NOT NULL / 입력 | 참여자 표시명 |
| password_hash | VARCHAR(255) | NULL / NULL | 이메일 가입 시 필수, 소셜 전용은 NULL |
| created_at | DATETIME(3) | NOT NULL / 현재 시각 | 가입 시각 |

**`oauth_identity` (선택)**: `id BIGINT UNSIGNED PK AUTO_INCREMENT`; `user_id BIGINT UNSIGNED NOT NULL FK→app_user.id`; `provider VARCHAR(12) NOT NULL`(`GOOGLE/KAKAO`); `subject VARCHAR(255) NOT NULL`. `UK(provider, subject)`, subject 대소문자 구분.

**`move_project` (M)**: `id BIGINT UNSIGNED PK AUTO_INCREMENT`; `owner_id BIGINT UNSIGNED NOT NULL FK→app_user.id`; `name VARCHAR(100) NOT NULL`; `move_date DATE NOT NULL`; `create_key CHAR(36) NOT NULL`; `head_seq BIGINT UNSIGNED NOT NULL DEFAULT 0`; `created_at DATETIME(3) NOT NULL DEFAULT 현재 시각`; `deleted_at DATETIME(3) NULL`; `updated_at DATETIME(3) NULL`. `UK(owner_id, create_key)`, `INDEX(owner_id, deleted_at)`.

**`project_member` (M)**: `project_id BIGINT UNSIGNED NOT NULL PK/FK→move_project.id`; `user_id BIGINT UNSIGNED NOT NULL PK/FK→app_user.id`; `role VARCHAR(10) NOT NULL`(`EDITOR/VIEWER`); `joined_at DATETIME(3) NOT NULL DEFAULT 현재 시각`. 복합 PK, `INDEX(user_id, project_id)`, 소유자는 이 테이블에서 제외.

**`project_invite` (M)**: `id BIGINT UNSIGNED PK AUTO_INCREMENT`; `project_id BIGINT UNSIGNED NOT NULL FK`; `target_email VARCHAR(254) NOT NULL`; `role VARCHAR(10) NOT NULL`; `state VARCHAR(10) NOT NULL DEFAULT PENDING`(`PENDING/ACCEPTED/REVOKED/EXPIRED`); `open_email VARCHAR(254) NULL`(PENDING이면 target_email, 아니면 NULL); `token_hash BINARY(32) NOT NULL UK`; `token_cipher VARBINARY(512) NULL`; `expires_at DATETIME(3) NOT NULL`; `created_at DATETIME(3) NOT NULL DEFAULT 현재 시각`. `UK(project_id, open_email)`.

### 3.2 도면과 가구 배치

**`file_asset` (M)**: `id BIGINT UNSIGNED PK AUTO_INCREMENT`; `storage_type VARCHAR(10) NOT NULL`(`S3/LOCAL`); `object_key VARCHAR(500) NOT NULL`; `mime_type VARCHAR(100) NOT NULL`; `size_bytes BIGINT UNSIGNED NOT NULL`; `file_hash BINARY(32) NOT NULL`; `created_at DATETIME(3) NOT NULL DEFAULT 현재 시각`. `UK(storage_type, object_key)`.

**`floor_plan` (M)**: `project_id BIGINT UNSIGNED PK/FK→move_project.id`; `image_asset_id BIGINT UNSIGNED NOT NULL FK→file_asset.id`; `calibration JSON NULL`; `structure JSON NOT NULL`(초기 빈 walls/openings/rooms); `row_version BIGINT UNSIGNED NOT NULL DEFAULT 1`. 원문 형식은 PNG/JPEG·10MB 제안.

**`furniture_model` (M)**: `id BIGINT UNSIGNED PK AUTO_INCREMENT`; `name VARCHAR(80) NOT NULL`; `category VARCHAR(40) NOT NULL`; `model_asset_id BIGINT UNSIGNED NULL FK→file_asset.id`; `preview_asset_id BIGINT UNSIGNED NULL FK→file_asset.id`; `width_mm/depth_mm/height_mm INT UNSIGNED NOT NULL`. `INDEX(category, name)`.

**`furniture_item` (M)**: `id BIGINT UNSIGNED PK AUTO_INCREMENT`; `project_id BIGINT UNSIGNED NOT NULL FK`; `model_id BIGINT UNSIGNED NULL FK`; `name VARCHAR(80) NOT NULL`; `category VARCHAR(40) NOT NULL`; `width_mm/depth_mm/height_mm INT UNSIGNED NOT NULL`; `quantity INT UNSIGNED NOT NULL`; `item_status VARCHAR(12) NOT NULL`(`OWNED/PLANNED/DISPOSAL`); `is_moving BOOLEAN NOT NULL DEFAULT FALSE`; `row_version BIGINT UNSIGNED NOT NULL DEFAULT 1`; `create_key CHAR(36) NOT NULL`; `copy_slot INT UNSIGNED NOT NULL DEFAULT 0`. `UK(project_id,id)`, `UK(project_id,create_key,copy_slot)`, `INDEX(project_id,item_status,is_moving)`, `CHECK(is_moving=0 OR item_status='OWNED')`.

**`furniture_placement` (M)**: `id BIGINT UNSIGNED PK AUTO_INCREMENT`; `project_id BIGINT UNSIGNED NOT NULL FK`; `item_id BIGINT UNSIGNED NOT NULL FK`; `room_key VARCHAR(64) NULL`; `label_no INT UNSIGNED NOT NULL`; `x_mm/z_mm INT NOT NULL`; `yaw_deg DECIMAL(6,2) NOT NULL DEFAULT 0`(0≤값<360); `row_version BIGINT UNSIGNED NOT NULL DEFAULT 1`. 복합 참조 `FK(project_id,item_id)→furniture_item(project_id,id)`, `UK(project_id,label_no)`, `INDEX(project_id,room_key)`.

### 3.3 이삿짐·편집·공유

**`manual_cargo` (원문 M, 현재 확장)**: `id BIGINT UNSIGNED PK AUTO_INCREMENT`; `project_id BIGINT UNSIGNED NOT NULL FK`; `name VARCHAR(80) NOT NULL`; `category VARCHAR(40) NOT NULL`; `quantity INT UNSIGNED NOT NULL`; `room_key VARCHAR(64) NULL`; `width_mm/depth_mm/height_mm INT UNSIGNED NULL`; `create_key CHAR(36) NOT NULL`. `UK(project_id,create_key)`, `INDEX(project_id,room_key)`; 세 치수가 모두 있어야 부피 계산.

**`edit_event` (M)**: `id BIGINT UNSIGNED PK AUTO_INCREMENT`; `project_id BIGINT UNSIGNED NOT NULL FK`; `seq BIGINT UNSIGNED NOT NULL`; `command CHAR(36) NOT NULL`; `actor_id BIGINT UNSIGNED NOT NULL FK`; `operation VARCHAR(24) NOT NULL`(`CREATE/UPDATE/DELETE/UNDO/REDO`); `target_type VARCHAR(24) NOT NULL`; `target_key VARCHAR(64) NOT NULL`; `result_version BIGINT UNSIGNED NOT NULL`; `delta JSON NOT NULL`; `reverses_id BIGINT UNSIGNED NULL FK→edit_event.id`; `created_at DATETIME(3) NOT NULL DEFAULT 현재 시각`. `UK(project_id,seq)`, `UK(project_id,command_id)`(원문 설명은 command_id, 컬럼 표는 command로 불일치), 관련 인덱스와 동일 프로젝트 역참조 제약.

**`layout_version` (M)**: `id BIGINT UNSIGNED PK AUTO_INCREMENT`; `project_id BIGINT UNSIGNED NOT NULL FK`; `version_no INT UNSIGNED NOT NULL`; `through_seq BIGINT UNSIGNED NOT NULL`; `saved_by BIGINT UNSIGNED NOT NULL FK`; `scene JSON NOT NULL`; `created_at DATETIME(3) NOT NULL DEFAULT 현재 시각`. `UK(project_id,version_no)`, `UK(project_id,through_seq)`, 생성 뒤 불변.

**`share_link` (M)**: `id BIGINT UNSIGNED PK AUTO_INCREMENT`; `project_id BIGINT UNSIGNED NOT NULL FK`; `version_id BIGINT UNSIGNED NOT NULL FK`; `token_hash BINARY(32) NOT NULL UK`; `expires_at DATETIME(3) NOT NULL`; `revoked_at DATETIME(3) NULL`; `created_at DATETIME(3) NOT NULL DEFAULT 현재 시각`. 복합 참조 `FK(project_id,version_id)→layout_version(project_id,id)`, `INDEX(project_id,revoked_at)`.

### 3.4 업체 견적과 매칭(확장)

**`moving_company`**: `id BIGINT UNSIGNED PK AUTO_INCREMENT`; `manager_id BIGINT UNSIGNED NOT NULL UK/FK→app_user.id`; `name VARCHAR(100) NOT NULL`; `active BOOLEAN NOT NULL DEFAULT TRUE`.

**`move_condition`**: `project_id BIGINT UNSIGNED PK/FK`; `from_address/to_address VARCHAR(255) NULL`; `from_floor/to_floor SMALLINT NULL`; `from_elevator/to_elevator BOOLEAN NULL`. 발송 직전 주소·층·승강기·이사일 검증.

**`quote_request`**: `id BIGINT UNSIGNED PK AUTO_INCREMENT`; `project_id BIGINT UNSIGNED NOT NULL FK`; `create_key CHAR(36) NOT NULL`; `brief JSON NOT NULL`; `state VARCHAR(12) NOT NULL DEFAULT OPEN`(`OPEN/CLOSED/CANCELLED`); `cancel_reason VARCHAR(255) NULL`; `created_at DATETIME(3) NOT NULL DEFAULT 현재 시각`. `UK(project_id,create_key)`, `UK(project_id,id)`, 발송 후 brief 불변.

**`quote_offer`**: `id BIGINT UNSIGNED PK AUTO_INCREMENT`; `request_id BIGINT UNSIGNED NOT NULL FK`; `company_id BIGINT UNSIGNED NOT NULL FK`; `state VARCHAR(12) NOT NULL DEFAULT RECEIVED`(`RECEIVED/SUBMITTED/WITHDRAWN/CLOSED`); `base_won BIGINT UNSIGNED NULL`; `included_services TEXT NULL`; `extra_terms TEXT NULL`; `valid_until/submitted_at DATETIME(3) NULL`. `UK(request_id,company_id)`, `INDEX(company_id,state)`.

**`moving_match`**: `id BIGINT UNSIGNED PK AUTO_INCREMENT`; `project_id/request_id/offer_id BIGINT UNSIGNED NOT NULL FK`; `state VARCHAR(18) NOT NULL DEFAULT PENDING`(`PENDING/CONFIRMED/CANCEL_PENDING/REJECTED/CANCELLED/COMPLETED/EXPIRED`); `occupied_project_id BIGINT UNSIGNED NULL`(활성/완료면 project_id); `selected_at DATETIME(3) NOT NULL DEFAULT 현재 시각`; `confirmed_at DATETIME(3) NULL`; `cancel_requested_by BIGINT UNSIGNED NULL FK`; `cancel_reason VARCHAR(255) NULL`; `cancel_approved_by BIGINT UNSIGNED NULL FK`; `closed_at DATETIME(3) NULL`. `UK(occupied_project_id)`로 활성 선택 1건.

### 3.5 처분과 사진(확장)

**`disposal_detail`**: `item_id BIGINT UNSIGNED PK/FK→furniture_item.id`; `condition_note TEXT NULL`; `draft_title VARCHAR(120) NULL`; `draft_body TEXT NULL`; `planned_date DATE NULL`.

**`disposal_notice`**: `item_id BIGINT UNSIGNED PK/FK`; `notice_date DATE PK`; `created_at DATETIME(3) NOT NULL DEFAULT 현재 시각`; `cancelled_at DATETIME(3) NULL`. 복합 PK, 일정 변경 시 기존 알림 무효화.

**`waste_guide`**: `id BIGINT UNSIGNED PK AUTO_INCREMENT`; `district_code VARCHAR(12) NOT NULL`; `category VARCHAR(40) NOT NULL`(공통은 ALL); `guide_url VARCHAR(1024) NOT NULL`; `source_name VARCHAR(100) NOT NULL`; `verified_on DATE NOT NULL`. `UK(district_code,category)`, 프로젝트 FK 없는 운영 데이터.

**`item_photo`**: `id BIGINT UNSIGNED PK AUTO_INCREMENT`; `item_id BIGINT UNSIGNED NOT NULL FK`; `asset_id BIGINT UNSIGNED NOT NULL FK`; `purpose VARCHAR(8) NOT NULL`(`SALE/BEFORE/AFTER`); `pair_key CHAR(36) NULL`; `view_note VARCHAR(160) NULL`; `taken_at DATETIME(3) NULL`; `uploaded_at DATETIME(3) NOT NULL DEFAULT 현재 시각`. `INDEX(item_id,pair_key,purpose,uploaded_at)`, BEFORE/AFTER는 pair_key 필수.

## 4. JSON 계약

- `floor_plan.calibration`: `aPx[x,y], bPx[x,y], realMm`; `mm/px = realMm / pixelDistance`.
- `floor_plan.structure`: `schemaVersion`, walls, rooms(방향 있는 닫힌 wall 경계), openings. 좌표는 화면 왼쪽 위 원점, +X 오른쪽, +Z 아래, 3D +Y 높이, 단위 mm. 문 기본 개방각 90°.
- `layout_version.scene`: plan/calibration/rooms/walls/openings/items/placements/manualCargo/assets의 고정본. 공개 응답에서 이메일·주소·원본 object key 제외.
- `edit_event.delta`: `schemaVersion, changes[{type,id,before,after,baseVersion,resultVersion}]`.
- `quote_request.brief`: 이사일, 출발/도착 조건, cargoRows, knownVolumeM3, unknownRowCount의 발송 당시 고정본.

## 5. 관계와 도메인 경계

`move_project`가 회원/멤버·평면도·가구 원장/배치·편집 이벤트·저장본/공유 링크의 중심이다. 견적·처분은 확장 도메인으로 분리한다. Backend에서는 다른 도메인의 Repository를 직접 참조하지 않고 공개 Service로 접근한다.

## 6. 확인 필요

- AI 챗봇, 기타 AI와 MIBT의 데이터 모델·보존 정책이 없다.
- `edit_event.command`와 제약 설명의 `command_id` 명칭 불일치.
- 인증 방식을 확정한 뒤 `password_hash`와 `oauth_identity` 사용 범위를 결정해야 한다.
- 실제 구현 전 마이그레이션 도구와 MySQL 버전, JSON 인덱싱, 삭제/보존 기간을 확정해야 한다.
