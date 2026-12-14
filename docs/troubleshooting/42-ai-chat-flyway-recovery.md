# AI 챗봇 Flyway 복구

AI 기본 테이블은 `V12__ai_chat.sql`, 요청 무결성 컬럼과 제약은 `V13__ai_request_integrity.sql`에서 추가한다.
이미 성공한 마이그레이션 파일은 수정하지 않는다.

1. 변경 전에 DB 백업을 만들고 별도 복원 DB에서 행 수와 FK 무결성을 확인한다.
2. `flyway_schema_history`에서 V11~V13의 버전, checksum, success 값을 확인한다.
3. `information_schema.tables`, `columns`, `table_constraints`에서 `ai_conversation`, `ai_message`,
   `request_id`, `reply_to_message_id`, 상태 CHECK 및 요청별 UNIQUE를 확인한다.
4. MySQL DDL 부분 적용이 의심되면 자동 삭제나 `validateOnMigrate=false`로 우회하지 않는다. 실패 시점의 실제
   스키마와 Flyway 이력을 보존하고, 백업 복원 또는 현재 상태를 전제로 한 별도 후속 마이그레이션을 검토한다.
5. 복구 후 대화·메시지 행 수, 질문-답변 참조, 중복 request ID를 검증한 뒤 애플리케이션을 기동한다.
