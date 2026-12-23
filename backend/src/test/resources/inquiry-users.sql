-- Disposable browser verification accounts; test profile only.
INSERT INTO app_user (id, email, display_name, signup_completed, mibt_onboarding_status, role, created_at)
VALUES (1, 'owner@example.com', '문의 작성자', TRUE, 'SKIPPED', 'USER', CURRENT_TIMESTAMP),
       (2, 'other@example.com', '다른 회원', TRUE, 'SKIPPED', 'USER', CURRENT_TIMESTAMP),
       (3, 'admin@example.com', '문의 관리자', TRUE, 'SKIPPED', 'ADMIN', CURRENT_TIMESTAMP);
