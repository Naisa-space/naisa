package com.naisa.domain.user.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserService {

	private final AppUserRepository appUserRepository;

	@Transactional(readOnly = true)
	public AppUser getUser(Long userId) {
		return findUser(userId);
	}

	@Transactional
	public AppUser updateProfile(Long userId, String displayName) {
		AppUser user = findUser(userId);
		if (!user.isSignupCompleted()) {
			throw new BusinessException(ErrorCode.SIGNUP_INCOMPLETE);
		}
		user.updateProfile(displayName);
		appUserRepository.updateProfile(user);
		return user;
	}

	@Transactional(readOnly = true)
	public boolean isSignupCompleted(Long userId) {
		return findUser(userId).isSignupCompleted();
	}

	@Transactional
	public AppUser lockForMibtUpdate(Long userId) {
		return appUserRepository.findByIdForUpdate(userId)
			.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}

	@Transactional
	public void completeMibt(AppUser user, Long resultId) {
		user.completeMibt(resultId);
		if (appUserRepository.updateMibtState(user) != 1) {
			throw new BusinessException(ErrorCode.NOT_FOUND);
		}
	}

	@Transactional
	public void skipMibtOnboarding(Long userId) {
		int updated = appUserRepository.skipMibtOnboardingIfPending(userId, LocalDateTime.now(ZoneOffset.UTC));
		if (updated == 0) {
			findUser(userId);
		}
	}

	@Transactional
	public AppUser completeSignup(Long userId, String displayName) {
		AppUser user = findUser(userId);
		if (user.isSignupCompleted()) {
			throw new BusinessException(ErrorCode.SIGNUP_ALREADY_COMPLETED);
		}
		user.completeSignup(displayName);
		if (appUserRepository.completeSignup(user) != 1) {
			throw new BusinessException(ErrorCode.SIGNUP_ALREADY_COMPLETED);
		}
		return user;
	}

	private AppUser findUser(Long userId) {
		return appUserRepository.findById(userId)
			.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}
}
