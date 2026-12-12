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

1. 애플리케이션 쓰기를 중지하고 실패 시점 DB의 전체 백업을 만든다.
2. `flyway_schema_history`의 V9/V10 성공 여부와 실패 레코드를 확인한다.
3. `SHOW CREATE TABLE app_user`, `SHOW CREATE TABLE mibt_result`, `SHOW INDEX FROM mibt_result`로 실제 스키마와 영향을 받은 행을 기록한다.
4. `repair`는 실패 기록만 제거하고 해당 버전을 성공으로 등록하지 않는다. 부분 적용 스키마를 남긴 채 `repair` 후 `migrate`를 실행하면 V9가 다시 실행되어 재실패하므로 금지한다.
5. 우선 선택은 배포 직전 백업을 별도 DB에 복원해 V8 완료 상태와 행 수를 확인한 뒤 그 복원본에 V9·V10을 다시 적용하는 것이다.
6. 배포 직전 전체 복원이 불가능하면 DBA 검토 아래 부분 적용 객체와 데이터를 별도 보존 테이블·백업에 복사하고, FK와 행 수를 검증한 다음 스키마만 정확한 V8 상태로 되돌린다. 기존 데이터를 백업 없이 삭제하거나 자동 스크립트로 초기화하지 않는다.
7. 실제 스키마가 V8 상태와 일치할 때만 Flyway `repair`로 실패 기록을 제거하고 `migrate`를 재실행한다. 수동으로 성공 이력을 삽입하거나 checksum만 맞추지 않는다.
8. 보존한 데이터가 있다면 새 V9/V10 스키마에 검증된 절차로 복원하고 PK·FK·행 수를 다시 대조한다.
9. 스테이징 복제본에서 `repair` 이후 `migrate`, 애플리케이션 재기동, MIBT 제출·조회까지 성공하는지 확인한 뒤 운영에 적용한다.

## 롤백 원칙

결과 이력이나 사용자 데이터를 삭제하는 자동 롤백은 제공하지 않는다. 복구가 필요하면 백업 복원 또는 데이터 보존형 전진 마이그레이션을 선택하고, 적용 전후 행 수와 FK 무결성을 비교한다.
