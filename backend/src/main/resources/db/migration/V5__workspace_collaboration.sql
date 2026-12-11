-- 공동 편집의 기준이 되는 현재 배치. 프로젝트마다 하나다.
CREATE TABLE workspace_document (
    project_id BIGINT UNSIGNED NOT NULL PRIMARY KEY,
    seq BIGINT UNSIGNED NOT NULL,
    pages MEDIUMTEXT NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT fk_workspace_document_project FOREIGN KEY (project_id) REFERENCES move_project (id)
) DEFAULT CHARACTER SET utf8mb4;

-- 다시 보낸 편집을 한 번만 반영하기 위한 기록
CREATE TABLE edit_event (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    project_id BIGINT UNSIGNED NOT NULL,
    seq BIGINT UNSIGNED NOT NULL,
    command_id CHAR(36) NOT NULL,
    actor_id BIGINT UNSIGNED NOT NULL,
    delta MEDIUMTEXT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_edit_event_project_seq UNIQUE (project_id, seq),
    CONSTRAINT uk_edit_event_project_command UNIQUE (project_id, command_id),
    INDEX idx_edit_event_created (created_at),
    CONSTRAINT fk_edit_event_project FOREIGN KEY (project_id) REFERENCES move_project (id),
    CONSTRAINT fk_edit_event_actor FOREIGN KEY (actor_id) REFERENCES app_user (id)
) DEFAULT CHARACTER SET utf8mb4;
