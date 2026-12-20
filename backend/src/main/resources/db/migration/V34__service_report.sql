-- 21단계 회원·이사업체·리뷰 신고. 처리한 신고도 지우지 않는다.
-- target_id는 대상 종류에 따라 회원·업체·리뷰 ID다. 리뷰는 작성자가 지울 수 있어 FK를 두지 않고 신고 당시 본문을 남긴다.
CREATE TABLE service_report (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    reporter_id BIGINT UNSIGNED NOT NULL,
    target_type VARCHAR(16) NOT NULL,
    target_id BIGINT UNSIGNED NOT NULL,
    target_user_id BIGINT UNSIGNED NOT NULL,
    match_id BIGINT UNSIGNED NULL,
    target_snapshot VARCHAR(1000) NULL,
    reason VARCHAR(24) NOT NULL,
    detail VARCHAR(1000) NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'RECEIVED',
    handled_by BIGINT UNSIGNED NULL,
    handle_reason VARCHAR(500) NULL,
    handled_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    -- 같은 회원이 같은 대상에 낸 접수 상태 신고를 하나로 막는다. 처리하면 NULL이 되어 새로 신고할 수 있다.
    open_key VARCHAR(64) GENERATED ALWAYS AS (
        CASE WHEN status = 'RECEIVED' THEN CONCAT(reporter_id, ':', target_type, ':', target_id) END
    ) STORED,
    CONSTRAINT uk_service_report_open UNIQUE (open_key),
    CONSTRAINT chk_service_report_target CHECK (target_type IN ('MEMBER', 'COMPANY', 'REVIEW')),
    CONSTRAINT chk_service_report_status CHECK (status IN ('RECEIVED', 'RESOLVED', 'DISMISSED')),
    CONSTRAINT chk_service_report_handled CHECK (status = 'RECEIVED'
        OR (handled_by IS NOT NULL AND handle_reason IS NOT NULL AND handled_at IS NOT NULL)),
    CONSTRAINT fk_service_report_reporter FOREIGN KEY (reporter_id) REFERENCES app_user (id),
    CONSTRAINT fk_service_report_target_user FOREIGN KEY (target_user_id) REFERENCES app_user (id),
    CONSTRAINT fk_service_report_match FOREIGN KEY (match_id) REFERENCES moving_match (id),
    CONSTRAINT fk_service_report_handler FOREIGN KEY (handled_by) REFERENCES app_user (id),
    INDEX idx_service_report_status (status, id),
    INDEX idx_service_report_target (target_type, target_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
