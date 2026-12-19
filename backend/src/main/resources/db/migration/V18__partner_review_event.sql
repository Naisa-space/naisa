-- 14단계 업체 가입 검토 이력. 제출·승인·반려를 시간순으로 모두 남긴다(덮어쓰지 않음).
-- moving_company.rejection_reason은 마지막 결과만 담고, 이전 검토 이력은 이 표에서 본다.
CREATE TABLE partner_review_event (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT UNSIGNED NOT NULL,
    event_type VARCHAR(16) NOT NULL,
    actor_id BIGINT UNSIGNED NOT NULL,
    reason VARCHAR(500) NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_partner_review_event_type CHECK (event_type IN ('SUBMITTED', 'APPROVED', 'REJECTED')),
    CONSTRAINT fk_partner_review_event_company FOREIGN KEY (company_id) REFERENCES moving_company (id),
    CONSTRAINT fk_partner_review_event_actor FOREIGN KEY (actor_id) REFERENCES app_user (id),
    INDEX idx_partner_review_event_company (company_id, id)
) DEFAULT CHARACTER SET utf8mb4;
