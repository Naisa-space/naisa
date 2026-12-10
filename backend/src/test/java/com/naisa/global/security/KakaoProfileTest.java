package com.naisa.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

class KakaoProfileTest {

	@Test
	void mapsOnlyConsentedNicknameEmailAndSubject() {
		var profile = NaisaOAuth2UserService.KakaoProfile.from(Map.of(
			"id", 12345,
			"kakao_account", Map.of("profile", Map.of("nickname", "닉네임"), "email", "user@example.com")));
		assertThat(profile.subject()).isEqualTo("12345");
		assertThat(profile.nickname()).isEqualTo("닉네임");
		assertThat(profile.email()).isEqualTo("user@example.com");
	}

	@Test
	void rejectsMissingConsentedFieldsInsteadOfInventingThem() {
		assertThatThrownBy(() -> NaisaOAuth2UserService.KakaoProfile.from(Map.of("id", 12345)))
			.isInstanceOf(OAuth2AuthenticationException.class);
		assertThatThrownBy(() -> NaisaOAuth2UserService.KakaoProfile.from(Map.of(
			"id", 12345, "kakao_account", Map.of("profile", Map.of("nickname", "닉네임")))))
			.isInstanceOf(OAuth2AuthenticationException.class);
	}
}
