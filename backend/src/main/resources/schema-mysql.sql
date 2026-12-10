CREATE TABLE IF NOT EXISTS app_user (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(254) NULL,
    display_name VARCHAR(60) NOT NULL,
    signup_completed BOOLEAN NOT NULL DEFAULT FALSE,
    password_hash VARCHAR(255) NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NULL
);

CREATE TABLE IF NOT EXISTS oauth_identity (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT UNSIGNED NOT NULL,
    provider VARCHAR(12) NOT NULL,
    subject VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NULL,
    CONSTRAINT uk_oauth_identity_provider_subject UNIQUE (provider, subject),
    CONSTRAINT fk_oauth_identity_user FOREIGN KEY (user_id) REFERENCES app_user (id)
);
