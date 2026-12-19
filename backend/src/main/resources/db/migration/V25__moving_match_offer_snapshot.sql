-- 선택할 때 요청자가 확인한 견적 조건. 업체가 나중에 견적을 고쳐도 매칭은 이 값으로 확정하고 보여 준다.
ALTER TABLE moving_match
    ADD COLUMN offer_revision INT NOT NULL AFTER offer_id,
    ADD COLUMN offer_total_won BIGINT NOT NULL AFTER offer_revision,
    ADD COLUMN offer_valid_until DATETIME(3) NOT NULL AFTER offer_total_won,
    ADD COLUMN offer_content MEDIUMTEXT NOT NULL AFTER offer_valid_until;
