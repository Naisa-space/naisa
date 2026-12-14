CREATE TABLE share_link (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    project_id BIGINT UNSIGNED NOT NULL,
    version_id BIGINT UNSIGNED NOT NULL,
    created_by BIGINT UNSIGNED NOT NULL,
    token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    expires_at DATETIME(3) NOT NULL,
    revoked_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_share_link_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_share_link_version FOREIGN KEY (project_id, version_id)
        REFERENCES layout_version (project_id, id),
    CONSTRAINT fk_share_link_creator FOREIGN KEY (created_by) REFERENCES app_user (id),
    INDEX idx_share_link_project_revoked (project_id, revoked_at)
) DEFAULT CHARACTER SET utf8mb4;
