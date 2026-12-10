package com.naisa.domain.user.domain;

public record OAuthIdentity(Long userId, OAuthProvider provider, String subject) {

	public OAuthIdentity {
		if (userId == null || provider == null) {
			throw new IllegalArgumentException("소셜 계정에 회원과 제공자가 필요합니다.");
		}
		if (subject == null || subject.isBlank()) {
			throw new IllegalArgumentException("소셜 사용자 식별자는 비어 있을 수 없습니다.");
		}
	}
}
