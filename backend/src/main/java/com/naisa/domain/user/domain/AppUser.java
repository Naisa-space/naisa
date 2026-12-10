package com.naisa.domain.user.domain;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AppUser {

	private Long id;

	private String email;

	private String displayName;
	private boolean signupCompleted;

	private String passwordHash;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;

	public AppUser(String displayName, String email) {
		this.displayName = requireDisplayName(displayName);
		this.email = normalizeEmail(email);
		this.signupCompleted = false;
		this.createdAt = LocalDateTime.now(ZoneOffset.UTC);
		this.updatedAt = createdAt;
	}

	public void updateProfile(String displayName) {
		this.displayName = requireDisplayName(displayName);
		this.updatedAt = LocalDateTime.now(ZoneOffset.UTC);
	}

	public void completeSignup(String displayName) {
		if (signupCompleted) {
			throw new IllegalStateException("이미 가입을 완료했습니다.");
		}
		updateProfile(displayName);
		this.signupCompleted = true;
	}

	private static String requireDisplayName(String displayName) {
		if (displayName == null || displayName.isBlank()) {
			throw new IllegalArgumentException("표시 이름은 비어 있을 수 없습니다.");
		}
		return displayName.trim();
	}

	private static String normalizeEmail(String email) {
		return email == null || email.isBlank() ? null : email.trim();
	}
}
