-- 문의·피드백(#181). 로그인하지 않아도 보낼 수 있어 user_id는 비울 수 있다.
-- client_hash는 회원 번호나 IP의 SHA-256이며, 같은 사람이 짧은 시간에 너무 많이 보내지 못하게 셀 때만 쓴다.
CREATE TABLE inquiry (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT UNSIGNED NULL,
    category VARCHAR(16) NOT NULL,
    title VARCHAR(100) NOT NULL,
    content VARCHAR(2000) NOT NULL,
    email VARCHAR(254) NULL,
    client_hash CHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'RECEIVED',
    admin_memo VARCHAR(500) NULL,
    handled_by BIGINT UNSIGNED NULL,
    handled_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_inquiry_category CHECK (category IN ('QUESTION', 'BUG', 'SUGGESTION', 'OTHER')),
    CONSTRAINT chk_inquiry_status CHECK (status IN ('RECEIVED', 'RESOLVED')),
    CONSTRAINT fk_inquiry_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE SET NULL,
    CONSTRAINT fk_inquiry_handler FOREIGN KEY (handled_by) REFERENCES app_user (id) ON DELETE SET NULL,
    INDEX idx_inquiry_client_created (client_hash, created_at),
    INDEX idx_inquiry_status (status, id)
);
