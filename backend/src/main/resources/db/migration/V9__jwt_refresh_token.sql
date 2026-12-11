CREATE TABLE auth_refresh_token (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT UNSIGNED NOT NULL,
    session_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    expires_at DATETIME(3) NOT NULL,
    revoked_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_auth_refresh_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_auth_refresh_token_user FOREIGN KEY (user_id) REFERENCES app_user (id),
    INDEX idx_auth_refresh_token_user_active (user_id, revoked_at, expires_at),
    INDEX idx_auth_refresh_token_session (session_id, revoked_at)
) DEFAULT CHARACTER SET utf8mb4;
