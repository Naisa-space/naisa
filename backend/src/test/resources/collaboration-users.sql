-- 카카오 로그인 없이 공동 편집을 시험할 때 쓰는 사용자. 실행 방법은 docs/measurements/26-workspace-collaboration.md에 있다.
INSERT INTO app_user (id, email, display_name, signup_completed, mibt_onboarding_status, created_at)
VALUES (1, 'a@example.com', '민지', TRUE, 'SKIPPED', CURRENT_TIMESTAMP),
       (2, 'b@example.com', '준호', TRUE, 'SKIPPED', CURRENT_TIMESTAMP);
