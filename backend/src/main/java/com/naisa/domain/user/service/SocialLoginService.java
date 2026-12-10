package com.naisa.domain.user.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.domain.OAuthIdentity;
import com.naisa.domain.user.domain.OAuthProvider;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.domain.user.repository.OAuthIdentityRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SocialLoginService {

	private final AppUserRepository appUserRepository;
	private final OAuthIdentityRepository oAuthIdentityRepository;

	@Transactional
	public AppUser findOrCreateKakaoUser(String subject, String displayName, String email) {
		return oAuthIdentityRepository.findUserByProviderAndSubject(OAuthProvider.KAKAO, subject)
			.orElseGet(() -> createKakaoUser(subject, displayName, email));
	}

	@Transactional(readOnly = true)
	public AppUser findExistingKakaoUser(String subject) {
		return oAuthIdentityRepository.findUserByProviderAndSubject(OAuthProvider.KAKAO, subject)
			.orElseThrow(() -> new IllegalStateException("동시 가입 처리 후 회원을 찾을 수 없습니다."));
	}

	private AppUser createKakaoUser(String subject, String displayName, String email) {
		AppUser user = appUserRepository.save(new AppUser(displayName, email));
		oAuthIdentityRepository.insert(
			new OAuthIdentity(user.getId(), OAuthProvider.KAKAO, subject), LocalDateTime.now(ZoneOffset.UTC));
		return user;
	}
}
