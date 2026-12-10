package com.naisa.domain.user.service;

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
		user.updateProfile(displayName);
		appUserRepository.updateProfile(user);
		return user;
	}

	private AppUser findUser(Long userId) {
		return appUserRepository.findById(userId)
			.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}
}
