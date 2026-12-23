package com.naisa.global.security;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.service.SocialLoginService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class NaisaOAuth2UserService implements OAuth2UserService<OAuth2UserRequest, OAuth2User> {

	private final SocialLoginService socialLoginService;
	private final DefaultOAuth2UserService delegate = new DefaultOAuth2UserService();

	@Override
	public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
		OAuth2User kakaoUser = delegate.loadUser(userRequest);
		KakaoProfile profile = KakaoProfile.from(kakaoUser.getAttributes());
		AppUser user;
		try {
			user = socialLoginService.findOrCreateKakaoUser(
				profile.subject(), profile.nickname(), profile.email());
		}
		catch (DataIntegrityViolationException exception) {
			user = socialLoginService.findExistingKakaoUser(profile.subject());
		}

		if (user.getWithdrawnAt() != null) throw new OAuth2AuthenticationException("탈퇴한 계정입니다.");
		return new NaisaOAuth2User(
			user.getId(),
			user.getDisplayName(),
			Map.of("id", profile.subject()),
			java.util.List.of(new SimpleGrantedAuthority("ROLE_USER")));
	}

	record KakaoProfile(String subject, String nickname, String email) {

		static KakaoProfile from(Map<String, Object> attributes) {
			Object id = attributes.get("id");
			if (id == null) {
				throw new OAuth2AuthenticationException("카카오 회원번호가 없습니다.");
			}

			Map<String, Object> account = nestedMap(attributes.get("kakao_account"));
			Map<String, Object> profile = nestedMap(account.get("profile"));
			String nickname = stringValue(profile.get("nickname"));
			String email = stringValue(account.get("email"));
			if (nickname == null || nickname.trim().length() > 60 || email == null || email.length() > 254) {
				throw new OAuth2AuthenticationException("카카오 닉네임 또는 이메일을 제공받지 못했습니다.");
			}
			return new KakaoProfile(id.toString(), nickname.trim(), email.trim());
		}

		private static Map<String, Object> nestedMap(Object value) {
			if (!(value instanceof Map<?, ?> map)) {
				return Map.of();
			}
			Map<String, Object> result = new LinkedHashMap<>();
			map.forEach((key, nestedValue) -> {
				if (key instanceof String textKey) {
					result.put(textKey, nestedValue);
				}
			});
			return Collections.unmodifiableMap(result);
		}

		private static String stringValue(Object value) {
			return value instanceof String text && !text.isBlank() ? text : null;
		}
	}
}
