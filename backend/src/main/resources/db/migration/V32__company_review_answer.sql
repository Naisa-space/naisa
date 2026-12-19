-- 업체 답변. 리뷰마다 하나이며 리뷰를 지우면 함께 없어진다.
ALTER TABLE company_review
    ADD COLUMN answer VARCHAR(1000) NULL AFTER content,
    ADD COLUMN answered_by BIGINT UNSIGNED NULL AFTER answer,
    ADD COLUMN answered_at DATETIME(3) NULL AFTER answered_by,
    ADD COLUMN answer_updated_at DATETIME(3) NULL AFTER answered_at,
    ADD CONSTRAINT fk_company_review_answerer FOREIGN KEY (answered_by) REFERENCES app_user (id);
