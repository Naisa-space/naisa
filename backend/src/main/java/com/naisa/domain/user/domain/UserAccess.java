package com.naisa.domain.user.domain;

/** 요청마다 확인하는 계정 접근 정보. 토큰이 아니라 DB의 현재 값이라 승인·정지가 바로 반영된다. */
public record UserAccess(boolean signupCompleted, UserRole role) {

	public boolean has(UserRole required) {
		return signupCompleted && role == required;
	}
}
