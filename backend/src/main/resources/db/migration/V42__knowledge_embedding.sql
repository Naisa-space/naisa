-- 풍수 지식 문서 조각의 임베딩(#150). 글의 SHA-256과 모델이 같으면 다시 부르지 않고 재사용한다.
-- vector는 float32 리틀 엔디언 바이트를 Base64로 적은 값이다(1536차원이면 약 8KB).
CREATE TABLE knowledge_embedding (
    content_hash CHAR(64) NOT NULL,
    model VARCHAR(64) NOT NULL,
    dimensions SMALLINT UNSIGNED NOT NULL,
    vector MEDIUMTEXT NOT NULL,
    created_at DATETIME(3) NOT NULL,
    PRIMARY KEY (content_hash, model)
) DEFAULT CHARACTER SET utf8mb4;
