-- 견적 조회 성능 측정용 자료(빈 MySQL 전용, 모두 가짜 값). tools/measure/quotes.mjs가 쓴다.
-- 회원 1 요청자, 2 업체 담당자(전국 서비스), 업체 100곳, 프로젝트·요청 10,000건, 견적 약 50,000건
SET SESSION cte_max_recursion_depth = 100000;
SET @now = UTC_TIMESTAMP(3);

INSERT INTO app_user (id, email, display_name, signup_completed, mibt_onboarding_status, role, created_at)
WITH RECURSIVE n AS (SELECT 1 AS i UNION ALL SELECT i + 1 FROM n WHERE i < 101)
SELECT i, CONCAT('measure-', i, '@example.com'), CONCAT('측정 회원 ', i), TRUE, 'SKIPPED', IF(i = 1, 'USER', 'PARTNER'), @now FROM n;

INSERT INTO moving_company (id, manager_id, name, business_number, approval_status, created_at, updated_at)
SELECT id - 1, id, CONCAT('측정이사 ', id - 1), LPAD(id, 10, '0'), 'APPROVED', @now, @now FROM app_user WHERE id > 1;

CREATE TABLE measure_region (no INT PRIMARY KEY, code VARCHAR(16));
INSERT INTO measure_region VALUES (0, 'SEOUL'), (1, 'BUSAN'), (2, 'DAEGU'), (3, 'INCHEON'), (4, 'GWANGJU'), (5, 'DAEJEON'),
    (6, 'ULSAN'), (7, 'SEJONG'), (8, 'GYEONGGI'), (9, 'GANGWON'), (10, 'CHUNGBUK'), (11, 'CHUNGNAM'), (12, 'JEONBUK'),
    (13, 'JEONNAM'), (14, 'GYEONGBUK'), (15, 'GYEONGNAM'), (16, 'JEJU');
INSERT INTO moving_company_region (company_id, region_code)
SELECT c.id, r.code FROM moving_company c JOIN measure_region r ON c.id = 1 OR r.no = c.id % 17;

INSERT INTO move_project (id, owner_id, name, create_key, created_at)
WITH RECURSIVE n AS (SELECT 1 AS i UNION ALL SELECT i + 1 FROM n WHERE i < 10000)
SELECT i, 1, CONCAT('측정 ', i), UUID(), @now FROM n;

-- 요청의 40%가 모집 중이다. 나머지는 마감·취소다.
INSERT INTO quote_request (id, project_id, created_by, create_key, status, from_region, to_region, from_address, to_address,
    move_date, preferred_time, move_type, published_at, closes_at, created_at, updated_at)
SELECT p.id, p.id, 1, UUID(), IF(p.id % 10 < 4, 'OPEN', IF(p.id % 10 < 8, 'CLOSED', 'CANCELLED')), f.code, t.code, '측정 주소', '측정 주소',
    DATE(@now) + INTERVAL 10 DAY, 'MORNING', 'HOME', @now - INTERVAL p.id MINUTE,
    @now + INTERVAL IF(p.id % 10 < 4, 5, -1) DAY, @now, @now
FROM move_project p JOIN measure_region f ON f.no = p.id % 17 JOIN measure_region t ON t.no = p.id % 13;

-- 요청마다 5건, 1번 요청만 업체 100곳이 모두 낸다.
INSERT INTO quote_offer (request_id, company_id, submit_key, base_won, total_won, vehicle_size, vehicle_count, crew_count,
    valid_until, submitted_by, submitted_at, updated_at)
WITH RECURSIVE n AS (SELECT 0 AS i UNION ALL SELECT i + 1 FROM n WHERE i < 99)
SELECT r.id, 1 + (r.id * 7 + n.i) % 100, UUID(), 700000 + n.i * 10000, 800000 + n.i * 10000, 'TON_5', 1, 3,
    @now + INTERVAL 4 DAY, 2 + (r.id * 7 + n.i) % 100, @now, @now
FROM quote_request r JOIN n ON n.i < IF(r.id = 1, 100, 5);
INSERT INTO quote_offer_cost (offer_id, kind, sort_order, name, amount_won, condition_text)
SELECT o.id, k.kind, 0, k.kind, 100000, IF(k.kind = 'CONDITIONAL', '조건', NULL) FROM quote_offer o
JOIN (SELECT 'DETAIL' AS kind UNION ALL SELECT 'CONDITIONAL') k;
INSERT INTO quote_offer_service (offer_id, service_code) SELECT id, 'FULL_PACKING' FROM quote_offer;
ANALYZE TABLE quote_request, quote_offer, quote_offer_cost, quote_offer_service, move_project;
DROP TABLE measure_region;
