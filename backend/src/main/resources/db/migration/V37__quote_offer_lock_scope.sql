-- 외래키를 받치는 인덱스에 자주 바뀌는 상태가 있으면, 상태만 바꿔도 InnoDB가 부모 행에 공유 잠금을 건다.
-- 매칭 수락이 요청 행을 잡은 채 다른 업체 행을 기다려, 그 행을 먼저 잡고 요청을 기다리는 쪽과 교착이 됐다.
-- 업체별 견적 수가 적어 상태는 읽은 뒤 걸러도 된다.
-- MySQL은 DDL마다 커밋하므로, 중단돼도 다시 실행할 수 있게 한 파일에 ALTER 하나만 둔다(moving_match는 V38).
ALTER TABLE quote_offer
    ADD INDEX idx_quote_offer_company_submitted (company_id, submitted_at),
    DROP INDEX idx_quote_offer_company;
