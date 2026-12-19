-- 18단계 업체 매칭. 요청자가 고른 견적 하나마다 한 행이며, 끝난 매칭도 지우지 않는다.
-- 업체는 견적(quote_offer.company_id)으로 정해지므로 따로 저장하지 않는다.
CREATE TABLE moving_match (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    project_id BIGINT UNSIGNED NOT NULL,
    request_id BIGINT UNSIGNED NOT NULL,
    offer_id BIGINT UNSIGNED NOT NULL,
    select_key CHAR(36) NOT NULL,
    state VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    selected_by BIGINT UNSIGNED NOT NULL,
    selected_at DATETIME(3) NOT NULL,
    confirmed_at DATETIME(3) NULL,
    cancel_requested_side VARCHAR(12) NULL,
    cancel_requested_by BIGINT UNSIGNED NULL,
    cancel_requested_at DATETIME(3) NULL,
    cancel_reason VARCHAR(255) NULL,
    cancel_approved_by BIGINT UNSIGNED NULL,
    cancel_rejected_at DATETIME(3) NULL,
    started_at DATETIME(3) NULL,
    completed_at DATETIME(3) NULL,
    closed_at DATETIME(3) NULL,
    close_reason VARCHAR(24) NULL,
    reject_reason VARCHAR(255) NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_moving_match_request_key UNIQUE (request_id, select_key),
    CONSTRAINT chk_moving_match_state CHECK (state IN ('PENDING', 'CONFIRMED', 'CANCEL_PENDING', 'IN_PROGRESS',
        'COMPLETED', 'REJECTED', 'CANCELLED', 'EXPIRED')),
    CONSTRAINT chk_moving_match_cancel_side CHECK (cancel_requested_side IN ('REQUESTER', 'COMPANY')),
    CONSTRAINT fk_moving_match_project FOREIGN KEY (project_id) REFERENCES move_project (id),
    CONSTRAINT fk_moving_match_request FOREIGN KEY (request_id) REFERENCES quote_request (id),
    CONSTRAINT fk_moving_match_offer FOREIGN KEY (offer_id) REFERENCES quote_offer (id),
    CONSTRAINT fk_moving_match_selector FOREIGN KEY (selected_by) REFERENCES app_user (id),
    CONSTRAINT fk_moving_match_cancel_requester FOREIGN KEY (cancel_requested_by) REFERENCES app_user (id),
    CONSTRAINT fk_moving_match_cancel_approver FOREIGN KEY (cancel_approved_by) REFERENCES app_user (id),
    INDEX idx_moving_match_project (project_id, state, id),
    INDEX idx_moving_match_offer (offer_id, state),
    INDEX idx_moving_match_state (state, id)
) DEFAULT CHARACTER SET utf8mb4;

-- 상태가 바뀔 때마다 한 줄씩 남긴다. 고치거나 지우지 않는다. 시간이 지나 자동으로 끝난 변경은 actor가 없다.
CREATE TABLE moving_match_event (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    match_id BIGINT UNSIGNED NOT NULL,
    type VARCHAR(24) NOT NULL,
    state VARCHAR(16) NOT NULL,
    actor_side VARCHAR(12) NULL,
    actor_id BIGINT UNSIGNED NULL,
    reason VARCHAR(255) NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT fk_moving_match_event_match FOREIGN KEY (match_id) REFERENCES moving_match (id),
    CONSTRAINT fk_moving_match_event_actor FOREIGN KEY (actor_id) REFERENCES app_user (id),
    INDEX idx_moving_match_event_match (match_id, id)
) DEFAULT CHARACTER SET utf8mb4;
