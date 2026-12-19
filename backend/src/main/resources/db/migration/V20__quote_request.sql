-- 15단계 사용자 이사 견적 요청. 작성 중(DRAFT)에는 고칠 수 있고, 게시(OPEN)하면 조건·첨부를 고정한다.
-- 같은 요청을 다시 보내도 UK(project_id, create_key)로 하나만 만든다(docs/06_ERD.md 원문 정책).
CREATE TABLE quote_request (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    project_id BIGINT UNSIGNED NOT NULL,
    created_by BIGINT UNSIGNED NOT NULL,
    create_key CHAR(36) NOT NULL,
    status VARCHAR(12) NOT NULL DEFAULT 'DRAFT',
    previous_request_id BIGINT UNSIGNED NULL,
    from_postal_code CHAR(5) NULL,
    from_address VARCHAR(255) NULL,
    from_address_detail VARCHAR(100) NULL,
    from_region VARCHAR(16) NULL,
    from_floor SMALLINT NULL,
    from_elevator BOOLEAN NULL,
    from_parking VARCHAR(16) NULL,
    to_postal_code CHAR(5) NULL,
    to_address VARCHAR(255) NULL,
    to_address_detail VARCHAR(100) NULL,
    to_region VARCHAR(16) NULL,
    to_floor SMALLINT NULL,
    to_elevator BOOLEAN NULL,
    to_parking VARCHAR(16) NULL,
    move_date DATE NULL,
    preferred_time VARCHAR(16) NULL,
    move_type VARCHAR(32) NULL,
    include_inventory BOOLEAN NOT NULL DEFAULT TRUE,
    attach_layout BOOLEAN NOT NULL DEFAULT TRUE,
    memo VARCHAR(1000) NULL,
    inventory_snapshot MEDIUMTEXT NULL,
    layout_version_id BIGINT UNSIGNED NULL,
    published_at DATETIME(3) NULL,
    closes_at DATETIME(3) NULL,
    cancelled_at DATETIME(3) NULL,
    cancel_reason VARCHAR(255) NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_quote_request_project_key UNIQUE (project_id, create_key),
    CONSTRAINT chk_quote_request_status CHECK (status IN ('DRAFT', 'OPEN', 'CLOSED', 'CANCELLED')),
    CONSTRAINT fk_quote_request_project FOREIGN KEY (project_id) REFERENCES move_project (id),
    CONSTRAINT fk_quote_request_creator FOREIGN KEY (created_by) REFERENCES app_user (id),
    CONSTRAINT fk_quote_request_previous FOREIGN KEY (previous_request_id) REFERENCES quote_request (id),
    CONSTRAINT fk_quote_request_layout FOREIGN KEY (layout_version_id) REFERENCES layout_version (id),
    INDEX idx_quote_request_project (project_id, status, id),
    INDEX idx_quote_request_open (status, from_region, closes_at)
) DEFAULT CHARACTER SET utf8mb4;

-- 요청한 부가 서비스. 코드는 13단계 MovingServiceType(SERVICE_OPTION)을 쓴다.
CREATE TABLE quote_request_service (
    request_id BIGINT UNSIGNED NOT NULL,
    service_code VARCHAR(32) NOT NULL,
    PRIMARY KEY (request_id, service_code),
    CONSTRAINT fk_quote_request_service_request FOREIGN KEY (request_id) REFERENCES quote_request (id)
) DEFAULT CHARACTER SET utf8mb4;
