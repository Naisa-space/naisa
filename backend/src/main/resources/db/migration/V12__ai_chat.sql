CREATE TABLE ai_conversation (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    project_id BIGINT UNSIGNED NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    title VARCHAR(80) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    INDEX idx_ai_conversation_owner (project_id, user_id, updated_at),
    CONSTRAINT fk_ai_conversation_project FOREIGN KEY (project_id) REFERENCES move_project (id),
    CONSTRAINT fk_ai_conversation_user FOREIGN KEY (user_id) REFERENCES app_user (id)
);

CREATE TABLE ai_message (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    conversation_id BIGINT UNSIGNED NOT NULL,
    role VARCHAR(12) NOT NULL,
    status VARCHAR(12) NOT NULL,
    content TEXT NOT NULL,
    input_tokens INT UNSIGNED NULL,
    output_tokens INT UNSIGNED NULL,
    created_at DATETIME(3) NOT NULL,
    INDEX idx_ai_message_conversation (conversation_id, created_at, id),
    CONSTRAINT chk_ai_message_role CHECK (role IN ('USER', 'ASSISTANT')),
    CONSTRAINT chk_ai_message_status CHECK (status IN ('COMPLETED', 'FAILED')),
    CONSTRAINT fk_ai_message_conversation FOREIGN KEY (conversation_id) REFERENCES ai_conversation (id)
);
