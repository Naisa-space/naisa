package com.naisa.domain.user.domain;

import com.naisa.global.entity.BaseTimeEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "oauth_identity", uniqueConstraints = {
	@UniqueConstraint(name = "uk_oauth_identity_provider_subject", columnNames = { "provider", "subject" })
})
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OAuthIdentity extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private AppUser user;

	@Enumerated(EnumType.STRING)
	@Column(name = "provider", nullable = false, length = 12)
	private OAuthProvider provider;

	@Column(name = "subject", nullable = false, length = 255)
	private String subject;

	public OAuthIdentity(AppUser user, OAuthProvider provider, String subject) {
		if (subject == null || subject.isBlank()) {
			throw new IllegalArgumentException("소셜 사용자 식별자는 비어 있을 수 없습니다.");
		}
		this.user = user;
		this.provider = provider;
		this.subject = subject;
	}
}
