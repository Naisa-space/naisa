-- 신고 처리도 기존 관리자 감사 로그에 남긴다.
ALTER TABLE admin_audit_log
    DROP CHECK chk_admin_audit_action,
    ADD CONSTRAINT chk_admin_audit_action CHECK (action IN ('PARTNER_APPROVE', 'PARTNER_REJECT', 'PARTNER_SUSPEND',
        'PARTNER_RESUME', 'REPORT_RESOLVE', 'REPORT_DISMISS'));
