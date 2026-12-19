-- 프로젝트마다 진행 중이거나 완료한 매칭을 하나로 막는다(docs/06_ERD.md 원문 UK(occupied_project_id)).
-- 상태에서 계산하는 열이라 코드가 빠뜨려도 어긋나지 않는다. 끝난 매칭은 NULL이라 여러 개 남을 수 있다.
ALTER TABLE moving_match
    ADD COLUMN occupied_project_id BIGINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN state IN ('PENDING', 'CONFIRMED', 'CANCEL_PENDING', 'IN_PROGRESS', 'COMPLETED') THEN project_id END
    ) STORED,
    ADD CONSTRAINT uk_moving_match_occupied UNIQUE (occupied_project_id);
