-- 20단계 이사업체 리뷰. 이사를 마친 매칭마다 한 건이며, 지우면 행을 없애 다시 쓸 수 있다.
CREATE TABLE company_review (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    match_id BIGINT UNSIGNED NOT NULL,
    company_id BIGINT UNSIGNED NOT NULL,
    author_id BIGINT UNSIGNED NOT NULL,
    content VARCHAR(1000) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NULL,
    CONSTRAINT uk_company_review_match UNIQUE (match_id),
    CONSTRAINT fk_company_review_match FOREIGN KEY (match_id) REFERENCES moving_match (id),
    CONSTRAINT fk_company_review_company FOREIGN KEY (company_id) REFERENCES moving_company (id),
    CONSTRAINT fk_company_review_author FOREIGN KEY (author_id) REFERENCES app_user (id),
    INDEX idx_company_review_company (company_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
