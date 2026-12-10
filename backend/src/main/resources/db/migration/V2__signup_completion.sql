-- 기존 회원은 이미 서비스를 이용 중이므로 가입 완료 상태로 이관한다.
-- 컬럼을 수동 반영한 기존 환경에서도 안전하게 한 번만 추가한다.
SET @signup_completed_exists = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'app_user'
      AND column_name = 'signup_completed'
);
SET @add_signup_completed = IF(
    @signup_completed_exists = 0,
    'ALTER TABLE app_user ADD COLUMN signup_completed BOOLEAN NOT NULL DEFAULT TRUE AFTER display_name',
    'SELECT 1'
);
PREPARE add_signup_completed_statement FROM @add_signup_completed;
EXECUTE add_signup_completed_statement;
DEALLOCATE PREPARE add_signup_completed_statement;

-- 이후 생성되는 신규 회원은 추가 정보 입력 전 상태로 저장한다.
ALTER TABLE app_user ALTER COLUMN signup_completed SET DEFAULT FALSE;
