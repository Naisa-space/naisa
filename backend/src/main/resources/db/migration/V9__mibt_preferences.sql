CREATE TABLE mibt_result (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,
    mode VARCHAR(10) NOT NULL,
    result_type VARCHAR(3) NOT NULL,
    tied_types VARCHAR(47) NOT NULL,
    question_version VARCHAR(30) NOT NULL,
    scoring_version VARCHAR(30) NOT NULL,
    completed_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_mibt_result_user FOREIGN KEY (user_id) REFERENCES app_user (id),
    CONSTRAINT chk_mibt_result_mode CHECK (mode IN ('QUICK', 'DETAILED'))
);

CREATE INDEX idx_mibt_result_user_completed ON mibt_result (user_id, completed_at DESC, id DESC);

-- 마이그레이션 이전 회원은 신규 온보딩 대상이 아니므로 SKIPPED로 초기화한다.
ALTER TABLE app_user
    ADD COLUMN mibt_onboarding_status VARCHAR(16) NOT NULL DEFAULT 'SKIPPED' AFTER signup_completed,
    ADD COLUMN latest_mibt_result_id BIGINT UNSIGNED NULL AFTER mibt_onboarding_status,
    ADD CONSTRAINT fk_app_user_latest_mibt_result
        FOREIGN KEY (latest_mibt_result_id) REFERENCES mibt_result (id);

ALTER TABLE app_user ALTER COLUMN mibt_onboarding_status SET DEFAULT 'PENDING';
