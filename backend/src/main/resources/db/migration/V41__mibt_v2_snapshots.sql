-- Preserve all historical classifications. Missing historical scores stay unknown.
ALTER TABLE mibt_result
    MODIFY COLUMN result_type VARCHAR(3) NULL,
    ADD COLUMN test_version INT NOT NULL DEFAULT 1,
    ADD COLUMN type_version VARCHAR(30) NOT NULL DEFAULT 'mibt-types-v1',
    ADD COLUMN scores_json TEXT NULL;

CREATE TABLE project_mibt_preference (
    project_id BIGINT UNSIGNED NOT NULL PRIMARY KEY,
    result_id BIGINT UNSIGNED NOT NULL,
    applied_by BIGINT UNSIGNED NOT NULL,
    applied_at DATETIME(3) NOT NULL,
    CONSTRAINT fk_project_mibt_project FOREIGN KEY (project_id) REFERENCES move_project(id) ON DELETE CASCADE,
    CONSTRAINT fk_project_mibt_result FOREIGN KEY (result_id) REFERENCES mibt_result(id) ON DELETE CASCADE,
    CONSTRAINT fk_project_mibt_user FOREIGN KEY (applied_by) REFERENCES app_user(id)
);
