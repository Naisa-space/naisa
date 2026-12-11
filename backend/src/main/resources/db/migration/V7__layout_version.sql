-- 워크스페이스 버전 기록. 그 시점의 모든 페이지를 고정해 두고, 만든 뒤에는 바꾸지 않는다.
-- name이 NULL이면 자동 버전이다. 자동 버전은 프로젝트마다 최근 것만 남긴다.
CREATE TABLE layout_version (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    project_id BIGINT UNSIGNED NOT NULL,
    version_no INT UNSIGNED NOT NULL,
    name VARCHAR(40) NULL,
    through_seq BIGINT UNSIGNED NOT NULL,
    saved_by BIGINT UNSIGNED NOT NULL,
    page_count INT UNSIGNED NOT NULL,
    pages MEDIUMTEXT NOT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_layout_version_project_no UNIQUE (project_id, version_no),
    -- 공유 링크(share_link)가 같은 프로젝트의 버전만 가리키도록 복합 FK 대상으로 둔다.
    CONSTRAINT uk_layout_version_project_id UNIQUE (project_id, id),
    CONSTRAINT fk_layout_version_project FOREIGN KEY (project_id) REFERENCES move_project (id),
    CONSTRAINT fk_layout_version_saved_by FOREIGN KEY (saved_by) REFERENCES app_user (id)
) DEFAULT CHARACTER SET utf8mb4;
