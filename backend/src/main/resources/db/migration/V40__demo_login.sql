ALTER TABLE app_user ADD COLUMN demo_login_id VARCHAR(60) NULL;
ALTER TABLE app_user ADD CONSTRAINT uk_app_user_demo_login UNIQUE (demo_login_id);
