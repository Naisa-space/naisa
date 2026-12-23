package com.naisa.domain.user.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.user.domain.AccountWithdrawn;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.partner.service.PartnerAccessService;
import com.naisa.domain.quote.service.AccountQuotePolicyService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;

/** Deactivates an account without deleting workspaces, business records or inquiries. */
@Service
@RequiredArgsConstructor
public class AccountWithdrawalService {
	private final AppUserRepository users;
	private final ProjectService projects;
	private final PartnerAccessService partners;
	private final AccountQuotePolicyService quotes;
	private final TokenService tokens;
	private final ApplicationEventPublisher events;

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void withdraw(Long userId, String confirmation) {
		// Business operations lock project/company before account updates as well.
		projects.lockOwnedForWithdrawal(userId);
		partners.lockForWithdrawal(userId);
		AppUser user = users.findByIdForUpdate(userId).filter(account -> account.getWithdrawnAt() == null)
			.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
		if (!user.isSignupCompleted()) throw new BusinessException(ErrorCode.SIGNUP_INCOMPLETE);
		if (!(user.getDisplayName() + " 탈퇴하겠습니다.").equals(confirmation)) {
			throw new BusinessException(ErrorCode.WITHDRAWAL_CONFIRMATION);
		}
		quotes.requireWithdrawable(userId);
		if (users.withdraw(userId, LocalDateTime.now(ZoneOffset.UTC)) != 1) {
			throw new BusinessException(ErrorCode.UNAUTHORIZED);
		}
		tokens.revokeAll(userId);
		events.publishEvent(new AccountWithdrawn(userId));
	}
}
