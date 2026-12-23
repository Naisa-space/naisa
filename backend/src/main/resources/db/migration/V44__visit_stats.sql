-- 방문자 통계(#177). 화면에는 보이지 않고 운영 기록으로만 쓴다.
-- 방문자 키(익명 브라우저 ID 또는 회원 번호)는 SHA-256 해시만 저장한다.

-- 처음 방문한 날. 누적 방문자 수를 센다.
CREATE TABLE site_visitor (
    visitor_hash CHAR(64) NOT NULL PRIMARY KEY,
    first_visit_date DATE NOT NULL,
    created_at DATETIME(3) NOT NULL,
    INDEX idx_site_visitor_first_date (first_visit_date)
);

-- 날짜별 방문(하루 한 번). 집계한 뒤 90일이 지나면 지운다.
CREATE TABLE site_visit (
    visit_date DATE NOT NULL,
    visitor_hash CHAR(64) NOT NULL,
    member BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(3) NOT NULL,
    PRIMARY KEY (visit_date, visitor_hash)
);

-- 하루가 끝난 뒤 집계한 값. 날짜는 한국 날짜다.
CREATE TABLE daily_visit_stat (
    stat_date DATE NOT NULL PRIMARY KEY,
    visitor_count INT NOT NULL,
    member_visitor_count INT NOT NULL,
    new_visitor_count INT NOT NULL,
    cumulative_visitor_count BIGINT NOT NULL,
    signup_count INT NOT NULL,
    cumulative_user_count BIGINT NOT NULL,
    created_at DATETIME(3) NOT NULL
);
