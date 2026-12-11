-- 협업자 초대 링크. 프로젝트마다 하나이고, 다시 만들면 코드가 바뀌어 예전 링크로는 들어올 수 없다.
-- 소유자가 언제든 링크를 다시 복사할 수 있도록 코드는 그대로 둔다. 비밀번호는 해시만 둔다.
CREATE TABLE project_invite_link (
    project_id BIGINT UNSIGNED NOT NULL PRIMARY KEY,
    code CHAR(22) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    role VARCHAR(10) NOT NULL,
    password_hash VARCHAR(100) NULL,
    created_by BIGINT UNSIGNED NOT NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_project_invite_link_code UNIQUE (code),
    CONSTRAINT chk_project_invite_link_role CHECK (role IN ('EDITOR', 'VIEWER')),
    CONSTRAINT fk_project_invite_link_project FOREIGN KEY (project_id) REFERENCES move_project (id),
    CONSTRAINT fk_project_invite_link_creator FOREIGN KEY (created_by) REFERENCES app_user (id)
) DEFAULT CHARACTER SET utf8mb4;

-- 초대 비밀번호를 틀린 횟수. 4자리라 막지 않으면 금방 맞힐 수 있어 사람마다 잠근다.
CREATE TABLE project_invite_attempt (
    project_id BIGINT UNSIGNED NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    failures INT UNSIGNED NOT NULL,
    locked_until DATETIME(3) NULL,
    updated_at DATETIME(3) NOT NULL,
    PRIMARY KEY (project_id, user_id),
    CONSTRAINT fk_project_invite_attempt_project FOREIGN KEY (project_id) REFERENCES move_project (id),
    CONSTRAINT fk_project_invite_attempt_user FOREIGN KEY (user_id) REFERENCES app_user (id)
) DEFAULT CHARACTER SET utf8mb4;
