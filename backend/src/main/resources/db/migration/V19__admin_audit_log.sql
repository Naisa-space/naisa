-- 14단계 관리자 작업 감사 로그. 추가만 하고 고치거나 지우지 않는다.
-- 상태·역할·사유만 남기며 증빙 파일 내용·저장 위치·토큰은 남기지 않는다.
CREATE TABLE admin_audit_log (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    admin_id BIGINT UNSIGNED NOT NULL,
    action VARCHAR(32) NOT NULL,
    target_type VARCHAR(32) NOT NULL,
    target_id BIGINT UNSIGNED NOT NULL,
    target_user_id BIGINT UNSIGNED NULL,
    before_state VARCHAR(32) NULL,
    after_state VARCHAR(32) NULL,
    before_role VARCHAR(16) NULL,
    after_role VARCHAR(16) NULL,
    reason VARCHAR(500) NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_admin_audit_action CHECK (action IN ('PARTNER_APPROVE', 'PARTNER_REJECT', 'PARTNER_SUSPEND', 'PARTNER_RESUME')),
    CONSTRAINT fk_admin_audit_admin FOREIGN KEY (admin_id) REFERENCES app_user (id),
    INDEX idx_admin_audit_target (target_type, target_id, id),
    INDEX idx_admin_audit_created (created_at, id)
) DEFAULT CHARACTER SET utf8mb4;
