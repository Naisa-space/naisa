package com.naisa.domain.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.domain.OAuthIdentity;
import com.naisa.domain.user.domain.OAuthProvider;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.domain.user.repository.OAuthIdentityRepository;
import com.naisa.domain.user.repository.RefreshTokenRepository;

@SpringBootTest
@ActiveProfiles("test")
class SocialLoginServiceTest {

	@Autowired
	private SocialLoginService socialLoginService;

	@Autowired
	private AppUserRepository appUserRepository;

	@Autowired
	private OAuthIdentityRepository oAuthIdentityRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@BeforeEach
	void cleanUp() {
		refreshTokenRepository.deleteAll();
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

	@Test
	void doesNotMergeDifferentKakaoSubjectsWithSameEmail() {
		AppUser first = socialLoginService.findOrCreateKakaoUser("kakao-100", "첫 사용자", "same@example.com");
		AppUser second = socialLoginService.findOrCreateKakaoUser("kakao-200", "둘째 사용자", "same@example.com");
		assertThat(second.getId()).isNotEqualTo(first.getId());
		assertThat(appUserRepository.count()).isEqualTo(2);
	}

	@Test
	void rejectsDuplicateKakaoSubject() {
		AppUser first = socialLoginService.findOrCreateKakaoUser("kakao-100", "첫 사용자", null);
		AppUser unrelated = appUserRepository.save(new AppUser("다른 사용자", null));

		assertThatThrownBy(() -> oAuthIdentityRepository.insert(
			new OAuthIdentity(unrelated.getId(), OAuthProvider.KAKAO, "kakao-100"),
			LocalDateTime.now(ZoneOffset.UTC)))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThat(socialLoginService.findExistingKakaoUser("kakao-100").getId()).isEqualTo(first.getId());
	}

	@Test
	void concurrentLoginsResolveToOneAccount() throws Exception {
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService workers = Executors.newFixedThreadPool(2);
		try {
			Future<Long> first = workers.submit(() -> logInAfter(start));
			Future<Long> second = workers.submit(() -> logInAfter(start));
			start.countDown();

			assertThat(first.get(10, TimeUnit.SECONDS)).isEqualTo(second.get(10, TimeUnit.SECONDS));
			assertThat(oAuthIdentityRepository.count()).isEqualTo(1);
			assertThat(appUserRepository.count()).isEqualTo(1);
		}
		finally {
			workers.shutdownNow();
		}
	}

	private Long logInAfter(CountDownLatch start) throws InterruptedException {
		start.await();
		try {
			return socialLoginService.findOrCreateKakaoUser("same-kakao-user", "사용자", null).getId();
		}
		catch (DataIntegrityViolationException exception) {
			return socialLoginService.findExistingKakaoUser("same-kakao-user").getId();
		}
	}
}
