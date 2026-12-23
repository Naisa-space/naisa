-- 운영 관리자 계정 지정(#183). 관리자 지정 화면이 없어 마이그레이션으로 정한다.
-- 두 아이디는 운영에서 회원가입으로 먼저 만들어 두었다. 아이디가 없는 DB(로컬·새 환경)에서는 아무것도 바꾸지 않는다.
-- 비밀번호는 저장소에 두지 않는다.
UPDATE app_user SET role = 'ADMIN' WHERE login_id IN ('koadmin', 'kimadmin') AND role = 'USER';
