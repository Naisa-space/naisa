ALTER TABLE ai_message
    ADD COLUMN request_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL AFTER status,
    ADD COLUMN reply_to_message_id BIGINT UNSIGNED NULL AFTER request_id,
    DROP CHECK chk_ai_message_status,
    ADD CONSTRAINT chk_ai_message_status CHECK (status IN ('PROCESSING', 'COMPLETED', 'FAILED')),
    ADD CONSTRAINT uk_ai_message_request_role UNIQUE (conversation_id, request_id, role),
    ADD CONSTRAINT fk_ai_message_reply FOREIGN KEY (reply_to_message_id) REFERENCES ai_message (id),
    ADD INDEX idx_ai_message_processing (conversation_id, role, status);
