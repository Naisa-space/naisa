package com.naisa.domain.user.domain;

import com.naisa.global.entity.BaseTimeEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "app_user")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AppUser extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "email", length = 254)
	private String email;

	@Column(name = "display_name", nullable = false, length = 60)
	private String displayName;

	@Column(name = "password_hash", length = 255)
	private String passwordHash;

	public AppUser(String displayName, String email) {
		this.displayName = requireDisplayName(displayName);
		this.email = normalizeEmail(email);
	}

	public void updateProfile(String displayName) {
		this.displayName = requireDisplayName(displayName);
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
