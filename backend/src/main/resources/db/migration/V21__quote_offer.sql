-- 16단계 업체 견적. 요청 하나에 업체마다 한 행만 두고(UK), 수정은 같은 행의 revision을 올린다.
CREATE TABLE quote_offer (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    request_id BIGINT UNSIGNED NOT NULL,
    company_id BIGINT UNSIGNED NOT NULL,
    submit_key CHAR(36) NOT NULL,
    status VARCHAR(12) NOT NULL DEFAULT 'SUBMITTED',
    revision INT NOT NULL DEFAULT 1,
    base_won BIGINT NOT NULL,
    total_won BIGINT NOT NULL,
    vehicle_size VARCHAR(16) NOT NULL,
    vehicle_count SMALLINT NOT NULL,
    crew_count SMALLINT NOT NULL,
    valid_until DATETIME(3) NOT NULL,
    submitted_by BIGINT UNSIGNED NOT NULL,
    submitted_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    withdrawn_at DATETIME(3) NULL,
    withdraw_reason VARCHAR(255) NULL,
    CONSTRAINT uk_quote_offer_request_company UNIQUE (request_id, company_id),
    CONSTRAINT chk_quote_offer_status CHECK (status IN ('SUBMITTED', 'WITHDRAWN')),
    CONSTRAINT chk_quote_offer_price CHECK (base_won > 0 AND total_won >= base_won),
    CONSTRAINT fk_quote_offer_request FOREIGN KEY (request_id) REFERENCES quote_request (id),
    CONSTRAINT fk_quote_offer_company FOREIGN KEY (company_id) REFERENCES moving_company (id),
    CONSTRAINT fk_quote_offer_submitter FOREIGN KEY (submitted_by) REFERENCES app_user (id),
    INDEX idx_quote_offer_company (company_id, status, submitted_at)
) DEFAULT CHARACTER SET utf8mb4;

-- 비용 항목. DETAIL·FIXED_EXTRA는 총액에 더하고 CONDITIONAL은 조건이 생길 때만 받으므로 더하지 않는다.
CREATE TABLE quote_offer_cost (
    offer_id BIGINT UNSIGNED NOT NULL,
    kind VARCHAR(16) NOT NULL,
    sort_order SMALLINT NOT NULL,
    name VARCHAR(50) NOT NULL,
    amount_won BIGINT NOT NULL,
    condition_text VARCHAR(200) NULL,
    PRIMARY KEY (offer_id, kind, sort_order),
    CONSTRAINT chk_quote_offer_cost_kind CHECK (kind IN ('DETAIL', 'FIXED_EXTRA', 'CONDITIONAL')),
    CONSTRAINT chk_quote_offer_cost_amount CHECK (amount_won > 0),
    CONSTRAINT chk_quote_offer_cost_condition CHECK (kind <> 'CONDITIONAL' OR condition_text IS NOT NULL),
    CONSTRAINT fk_quote_offer_cost_offer FOREIGN KEY (offer_id) REFERENCES quote_offer (id)
) DEFAULT CHARACTER SET utf8mb4;

-- 총액에 포함된 부가 서비스. 코드는 13단계 MovingServiceType(SERVICE_OPTION)을 쓴다.
CREATE TABLE quote_offer_service (
    offer_id BIGINT UNSIGNED NOT NULL,
    service_code VARCHAR(32) NOT NULL,
    PRIMARY KEY (offer_id, service_code),
    CONSTRAINT fk_quote_offer_service_offer FOREIGN KEY (offer_id) REFERENCES quote_offer (id)
) DEFAULT CHARACTER SET utf8mb4;
