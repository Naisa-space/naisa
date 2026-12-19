-- 19단계 서비스 알림. 수신자마다 한 행이며 실시간 전송과 관계없이 저장해 목록에서 다시 볼 수 있다.
-- 같은 사건은 UK(recipient_id, type, event_key)로 한 번만 저장한다. 본문과 이동 대상에는 연락처·주소를 담지 않는다.
-- 이동 대상 ID는 참고 값이라 FK를 두지 않는다. 권한은 이동한 화면이 다시 확인한다.
CREATE TABLE service_notification (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    recipient_id BIGINT UNSIGNED NOT NULL,
    type VARCHAR(32) NOT NULL,
    event_key VARCHAR(80) NOT NULL,
    body VARCHAR(255) NOT NULL,
    screen VARCHAR(24) NOT NULL,
    project_id BIGINT UNSIGNED NULL,
    request_id BIGINT UNSIGNED NULL,
    offer_id BIGINT UNSIGNED NULL,
    match_id BIGINT UNSIGNED NULL,
    created_at DATETIME(3) NOT NULL,
    read_at DATETIME(3) NULL,
    CONSTRAINT uk_service_notification_event UNIQUE (recipient_id, type, event_key),
    CONSTRAINT fk_service_notification_recipient FOREIGN KEY (recipient_id) REFERENCES app_user (id) ON DELETE CASCADE,
    INDEX idx_service_notification_recipient (recipient_id, id),
    INDEX idx_service_notification_unread (recipient_id, read_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 유효기간이 지난 견적을 1분마다 찾는다.
ALTER TABLE quote_offer ADD INDEX idx_quote_offer_expiry (status, valid_until);
