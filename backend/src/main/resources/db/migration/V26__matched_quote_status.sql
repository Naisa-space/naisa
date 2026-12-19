-- 매칭 확정 상태. 요청은 MATCHED, 선택된 견적은 MATCHED, 나머지 견적은 CLOSED로 남긴다.
ALTER TABLE quote_request
    DROP CHECK chk_quote_request_status,
    ADD CONSTRAINT chk_quote_request_status CHECK (status IN ('DRAFT', 'OPEN', 'CLOSED', 'MATCHED', 'CANCELLED'));

ALTER TABLE quote_offer
    DROP CHECK chk_quote_offer_status,
    ADD CONSTRAINT chk_quote_offer_status CHECK (status IN ('SUBMITTED', 'MATCHED', 'CLOSED', 'WITHDRAWN'));
