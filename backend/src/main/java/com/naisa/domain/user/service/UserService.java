package com.naisa.domain.user.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.domain.UserAccess;
import com.naisa.domain.user.domain.UserRole;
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
		AppUser user = appUserRepository.findByIdForUpdate(userId)
			.filter(account -> account.getWithdrawnAt() == null)
			.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
		if (!user.isSignupCompleted()) {
			throw new BusinessException(ErrorCode.SIGNUP_INCOMPLETE);
		}
		user.updateProfile(displayName);
		appUserRepository.updateProfile(user);
		return user;
	}

	/** 요청마다 확인하는 가입 완료 여부와 서비스 역할. 회원이 없으면 비어 있다. */
	@Transactional(readOnly = true)
	public Optional<UserAccess> findAccess(Long userId) {
		return appUserRepository.findAccess(userId);
	}

	/**
	 * 서비스 역할을 서버에서 다시 확인한다. 경로 권한(SecurityConfig)과 별도로 관리자 유스케이스 안에서도 확인해
	 * 경로 설정이 바뀌어도 관리자 작업이 열리지 않게 한다. 워크스페이스 역할(OWNER·EDITOR·VIEWER)과는 무관하다.
	 */
	@Transactional(readOnly = true)
	public void requireRole(Long userId, UserRole role) {
		if (findAccess(userId).filter(access -> access.has(role)).isEmpty()) {
			throw new BusinessException(role == UserRole.ADMIN ? ErrorCode.ADMIN_ROLE_REQUIRED
				: role == UserRole.PARTNER ? ErrorCode.PARTNER_ROLE_REQUIRED : ErrorCode.FORBIDDEN);
		}
	}

	/**
	 * 역할을 바꾼다. 현재 역할이 {@code expected}일 때만 바꾸고, 바뀌었으면 true다.
	 * 업체 승인처럼 다른 도메인의 트랜잭션 안에서 호출해 상태 변경과 함께 커밋되게 한다.
	 */
	@Transactional
	public boolean changeRole(Long userId, UserRole expected, UserRole role) {
		return appUserRepository.changeRole(userId, expected, role, LocalDateTime.now(ZoneOffset.UTC)) == 1;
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
			.filter(user -> user.getWithdrawnAt() == null)
			.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}
}
