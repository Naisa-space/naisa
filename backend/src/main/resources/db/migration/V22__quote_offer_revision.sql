-- 견적 변경 이력. 제출·수정·철회마다 그때의 내용 전체를 남기고 고치지 않는다.
CREATE TABLE quote_offer_revision (
    offer_id BIGINT UNSIGNED NOT NULL,
    revision INT NOT NULL,
    change_type VARCHAR(12) NOT NULL,
    total_won BIGINT NOT NULL,
    content MEDIUMTEXT NOT NULL,
    changed_by BIGINT UNSIGNED NOT NULL,
    created_at DATETIME(3) NOT NULL,
    PRIMARY KEY (offer_id, revision),
    CONSTRAINT chk_quote_offer_revision_type CHECK (change_type IN ('SUBMITTED', 'UPDATED', 'WITHDRAWN')),
    CONSTRAINT fk_quote_offer_revision_offer FOREIGN KEY (offer_id) REFERENCES quote_offer (id),
    CONSTRAINT fk_quote_offer_revision_user FOREIGN KEY (changed_by) REFERENCES app_user (id)
) DEFAULT CHARACTER SET utf8mb4;
