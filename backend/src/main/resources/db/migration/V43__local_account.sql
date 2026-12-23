-- 아이디·비밀번호로 가입한 계정(#169). 시연 계정(demo_login_id)과 따로 둔다. 비밀번호는 password_hash(BCrypt)를 같이 쓴다.
ALTER TABLE app_user ADD COLUMN login_id VARCHAR(20) NULL;
ALTER TABLE app_user ADD CONSTRAINT uk_app_user_login_id UNIQUE (login_id);
