-- 요청자가 선택할 때 남긴 연락처. 확정된 업체만 읽고, 매칭이 완료 없이 끝나면 지운다(NULL).
ALTER TABLE moving_match
    ADD COLUMN contact_name VARCHAR(50) NULL AFTER selected_at,
    ADD COLUMN contact_phone VARCHAR(20) NULL AFTER contact_name;
