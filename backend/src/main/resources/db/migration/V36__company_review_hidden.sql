-- 관리자 리뷰 숨김. 원본과 답변은 지우지 않고 공개 조회와 평점 집계에서만 뺀다.
ALTER TABLE company_review
    ADD COLUMN hidden_at DATETIME(3) NULL,
    ADD COLUMN hidden_by BIGINT UNSIGNED NULL,
    ADD COLUMN hidden_reason VARCHAR(500) NULL,
    ADD CONSTRAINT chk_company_review_hidden CHECK (hidden_at IS NULL OR (hidden_by IS NOT NULL AND hidden_reason IS NOT NULL)),
    ADD CONSTRAINT fk_company_review_hider FOREIGN KEY (hidden_by) REFERENCES app_user (id);

ALTER TABLE admin_audit_log
    DROP CHECK chk_admin_audit_action,
    ADD CONSTRAINT chk_admin_audit_action CHECK (action IN ('PARTNER_APPROVE', 'PARTNER_REJECT', 'PARTNER_SUSPEND',
        'PARTNER_RESUME', 'REPORT_RESOLVE', 'REPORT_DISMISS', 'REVIEW_HIDE'));
