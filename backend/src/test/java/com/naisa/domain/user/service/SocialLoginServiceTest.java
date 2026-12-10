package com.naisa.domain.user.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.domain.user.repository.OAuthIdentityRepository;

@SpringBootTest
@ActiveProfiles("test")
class SocialLoginServiceTest {

	@Autowired
	private SocialLoginService socialLoginService;

	@Autowired
	private AppUserRepository appUserRepository;

	@Autowired
	private OAuthIdentityRepository oAuthIdentityRepository;

	@BeforeEach
	void cleanUp() {
		oAuthIdentityRepository.deleteAll();
		appUserRepository.deleteAll();
	}

	@Test
	void createsUserOnFirstLoginAndReusesItOnNextLogin() {
		AppUser first = socialLoginService.findOrCreateKakaoUser("kakao-100", "첫 사용자", "first@example.com");
		AppUser second = socialLoginService.findOrCreateKakaoUser("kakao-100", "바뀐 카카오 이름", "other@example.com");

		assertThat(second.getId()).isEqualTo(first.getId());
		assertThat(second.getDisplayName()).isEqualTo("첫 사용자");
		assertThat(appUserRepository.count()).isEqualTo(1);
		assertThat(oAuthIdentityRepository.count()).isEqualTo(1);
	}
}
