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

CREATE TABLE IF NOT EXISTS move_project (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT UNSIGNED NOT NULL,
    name VARCHAR(100) NOT NULL,
    move_date DATE NOT NULL,
    create_key CHAR(36) NOT NULL,
    head_seq BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL,
    deleted_at DATETIME(3) NULL,
    updated_at DATETIME(3) NULL,
    CONSTRAINT uk_move_project_owner_create_key UNIQUE (owner_id, create_key),
    CONSTRAINT fk_move_project_owner FOREIGN KEY (owner_id) REFERENCES app_user (id),
    INDEX idx_move_project_owner_deleted (owner_id, deleted_at)
);

CREATE TABLE IF NOT EXISTS project_member (
    project_id BIGINT UNSIGNED NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    role VARCHAR(10) NOT NULL,
    joined_at DATETIME(3) NOT NULL,
    PRIMARY KEY (project_id, user_id),
    CONSTRAINT fk_project_member_project FOREIGN KEY (project_id) REFERENCES move_project (id),
    CONSTRAINT fk_project_member_user FOREIGN KEY (user_id) REFERENCES app_user (id),
    CONSTRAINT chk_project_member_role CHECK (role IN ('EDITOR', 'VIEWER')),
    INDEX idx_project_member_user_project (user_id, project_id)
);
