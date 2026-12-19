-- 17단계 관심 견적. 회원마다 따로 표시하며 같은 견적은 한 번만 담긴다(PK).
CREATE TABLE quote_offer_favorite (
    offer_id BIGINT UNSIGNED NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    created_at DATETIME(3) NOT NULL,
    PRIMARY KEY (offer_id, user_id),
    CONSTRAINT fk_quote_offer_favorite_offer FOREIGN KEY (offer_id) REFERENCES quote_offer (id),
    CONSTRAINT fk_quote_offer_favorite_user FOREIGN KEY (user_id) REFERENCES app_user (id)
) DEFAULT CHARACTER SET utf8mb4;
