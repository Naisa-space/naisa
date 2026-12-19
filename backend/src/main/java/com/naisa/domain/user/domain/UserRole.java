package com.naisa.domain.user.domain;

/**
 * 서비스 계정 역할. 워크스페이스의 OWNER·EDITOR·VIEWER(프로젝트 권한)와 별개다.
 * 역할은 서버만 정한다. 가입·프로필 수정 요청으로는 바꿀 수 없다.
 */
public enum UserRole {
	/** 일반 사용자. 모든 회원의 기본값이다. */
	USER,
	/** 관리자 승인을 받은 이사업체 회원. 업체 전용 API를 쓴다. */
	PARTNER,
	/** 운영 관리자. 업체 가입 승인·반려와 서비스 이용 상태를 관리한다. DB에서만 지정한다. */
	ADMIN
}
