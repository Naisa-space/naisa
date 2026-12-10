-- 기존 회원은 이미 서비스를 이용 중이므로 가입 완료 상태로 이관한다.
-- 새 설치는 schema-mysql.sql의 기본값 FALSE를 사용한다.
ALTER TABLE app_user ADD COLUMN signup_completed BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE app_user ALTER COLUMN signup_completed SET DEFAULT FALSE;
