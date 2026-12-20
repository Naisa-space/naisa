-- V37과 같은 이유로 프로젝트 외래키 인덱스에서 상태를 뺀다. 수락이 프로젝트 행을 기다리지 않게 한다.
ALTER TABLE moving_match
    ADD INDEX idx_moving_match_project_id (project_id, id),
    DROP INDEX idx_moving_match_project;
