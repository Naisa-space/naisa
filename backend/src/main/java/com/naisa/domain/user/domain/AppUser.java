package com.naisa.domain.user.domain;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import com.naisa.domain.mibt.domain.MibtOnboardingStatus;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AppUser {

	private Long id;

	private String email;

	private String displayName;
	private boolean signupCompleted;
	private MibtOnboardingStatus mibtOnboardingStatus;
	private Long latestMibtResultId;

	private String passwordHash;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;

	public AppUser(String displayName, String email) {
		this.displayName = requireDisplayName(displayName);
		this.email = normalizeEmail(email);
		this.signupCompleted = false;
		this.mibtOnboardingStatus = MibtOnboardingStatus.PENDING;
		this.createdAt = LocalDateTime.now(ZoneOffset.UTC);
		this.updatedAt = createdAt;
	}

	public void completeMibt(Long resultId) {
		this.mibtOnboardingStatus = MibtOnboardingStatus.COMPLETED;
		this.latestMibtResultId = resultId;
		this.updatedAt = LocalDateTime.now(ZoneOffset.UTC);
	}

	public void skipMibtOnboarding() {
		if (mibtOnboardingStatus == MibtOnboardingStatus.PENDING) {
			this.mibtOnboardingStatus = MibtOnboardingStatus.SKIPPED;
			this.updatedAt = LocalDateTime.now(ZoneOffset.UTC);
		}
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
