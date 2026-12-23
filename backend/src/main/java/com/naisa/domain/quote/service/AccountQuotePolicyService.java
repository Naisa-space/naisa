package com.naisa.domain.quote.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.springframework.stereotype.Service;
import com.naisa.domain.quote.repository.AccountQuoteRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AccountQuotePolicyService {
	private final AccountQuoteRepository repository;

	/** The caller locks owned projects and the managed company before checking. */
	public void requireWithdrawable(Long userId) {
		if (repository.hasUnfinishedBusiness(userId, LocalDateTime.now(ZoneOffset.UTC))) {
			throw new BusinessException(ErrorCode.WITHDRAWAL_ACTIVE_BUSINESS);
		}
	}
}
