-- 견적 E2E용 승인 업체 두 곳과 아직 신청하지 않은 회원 13(테스트 프로필 H2 전용). 사용자 1·2는 collaboration-users.sql이 만든다.
INSERT INTO app_user (id, email, display_name, signup_completed, mibt_onboarding_status, role, created_at)
VALUES (11, 'partner-a@example.com', '업체 담당자 A', TRUE, 'SKIPPED', 'PARTNER', CURRENT_TIMESTAMP),
       (12, 'partner-b@example.com', '업체 담당자 B', TRUE, 'SKIPPED', 'PARTNER', CURRENT_TIMESTAMP),
       (13, 'applicant@example.com', '신청 회원', TRUE, 'SKIPPED', 'USER', CURRENT_TIMESTAMP);
INSERT INTO moving_company (id, manager_id, name, business_number, phone, approval_status, created_at, updated_at)
VALUES (101, 11, '가온이사', '0000000011', '010-0000-0011', 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
       (102, 12, '나루이사', '0000000012', '010-0000-0012', 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
INSERT INTO moving_company_region (company_id, region_code) VALUES (101, 'SEOUL'), (102, 'SEOUL');
INSERT INTO moving_company_service (company_id, service_code) VALUES (101, 'HOME');
