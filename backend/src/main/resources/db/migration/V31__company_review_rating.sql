-- 서비스 평점. 1~5점 정수이며 리뷰마다 반드시 있다.
ALTER TABLE company_review
    ADD COLUMN rating TINYINT NOT NULL AFTER author_id,
    ADD CONSTRAINT chk_company_review_rating CHECK (rating BETWEEN 1 AND 5);
