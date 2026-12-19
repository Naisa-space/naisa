-- 서비스 계정 역할. 워크스페이스 역할(OWNER·EDITOR·VIEWER)과 별개다.
-- 기존 회원은 모두 일반 사용자(USER)로 두어 지금 권한과 기능을 그대로 유지한다.
-- ADMIN은 API로 부여하지 않고 운영자가 DB에서 직접 지정한다(docs/07_API_SPEC.md).
ALTER TABLE app_user ADD COLUMN role VARCHAR(16) NOT NULL DEFAULT 'USER';
ALTER TABLE app_user ADD CONSTRAINT chk_app_user_role CHECK (role IN ('USER', 'PARTNER', 'ADMIN'));
