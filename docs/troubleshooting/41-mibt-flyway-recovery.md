# MIBT Flyway 마이그레이션 점검 및 복구

## 적용 순서

최신 `main`의 V7은 워크스페이스 버전 기록, V8은 평면도 이미지 스키마다. MIBT 기본 스키마는 `V9__mibt_preferences.sql`, 유사 유형 보존 필드는 `V10__mibt_nearby_types.sql`에서 추가한다. 이미 적용된 버전 파일은 수정하지 않고 후속 버전으로만 변경한다.

운영 반영 전에는 운영 데이터의 별도 백업을 만들고 아래를 확인한다.

1. `flyway_schema_history`에 V1~V8이 성공 상태로 한 번씩 기록되어 있는지 확인한다. 과거 MIBT PR의 V7/V8 파일은 `main`에 적용된 적이 없어야 한다.
2. `app_user.id`가 `BIGINT UNSIGNED`인지 확인한다.
3. V9 적용 후 `mibt_result`, `app_user.mibt_onboarding_status`, `app_user.latest_mibt_result_id`, FK와 인덱스가 모두 존재하는지 확인한다.
4. V10 적용 후 `mibt_result.nearby_types`가 `NOT NULL DEFAULT ''`인지 확인한다.
5. 기존 `app_user` 행 수와 주요 식별자 표본이 적용 전 백업과 일치하는지 확인한다. 기존 회원의 온보딩 상태는 `SKIPPED`여야 한다.

## 부분 실패 처리

MySQL DDL은 문장 단위로 커밋될 수 있으므로 실패했다고 전체 V9가 자동 롤백됐다고 가정하지 않는다. 자동 복구를 위해 기존 데이터나 테이블을 삭제하지 않는다.

1. 애플리케이션 쓰기를 중지하고 DB 백업을 만든다.
2. `flyway_schema_history`의 V9/V10 성공 여부와 실패 레코드를 확인한다.
3. `SHOW CREATE TABLE app_user`, `SHOW CREATE TABLE mibt_result`, `SHOW INDEX FROM mibt_result`로 실제 스키마를 기록한다.
4. 적용된 DDL과 미적용 DDL을 구분하고, 데이터 보존형 후속 마이그레이션을 작성한다. 이미 존재하는 컬럼·FK를 임의 삭제한 뒤 재실행하지 않는다.
5. 실제 스키마가 마이그레이션의 의도와 정확히 일치할 때만 Flyway `repair`로 실패 기록을 정리한다. 스키마 불일치 상태에서 checksum만 맞추지 않는다.
6. 스테이징 복제본에서 후속 마이그레이션, FK, 기존 데이터 행 수, MIBT 제출·조회까지 검증한 뒤 운영에 적용한다.

## 롤백 원칙

결과 이력이나 사용자 데이터를 삭제하는 자동 롤백은 제공하지 않는다. 복구가 필요하면 백업 복원 또는 데이터 보존형 전진 마이그레이션을 선택하고, 적용 전후 행 수와 FK 무결성을 비교한다.
