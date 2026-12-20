package com.naisa.domain.quote.service;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.admin.service.AdminPage;
import com.naisa.domain.quote.domain.QuoteOfferState;
import com.naisa.domain.quote.domain.QuoteRequestStatus;
import com.naisa.domain.quote.repository.AdminQuoteRepository;
import com.naisa.domain.user.domain.UserRole;
import com.naisa.domain.user.service.UserService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 관리자의 견적 요청·제출 현황. 조회만 하고 요청이나 견적을 바꾸는 동작은 두지 않는다.
 * 작성 중이거나 게시 전에 취소한 요청은 업체에 보낸 적이 없어 현황에서 뺀다.
 */
@Service
@RequiredArgsConstructor
public class AdminQuoteService {

	private final UserService userService;
	private final AdminQuoteRepository repository;
	private final QuoteRequestService requestService;

	@Transactional
	public AdminPage<AdminQuoteRequestSummary> requests(Long adminId, QuoteRequestStatus status, AdminQuoteFilter filter,
		int page, int size) {
		userService.requireRole(adminId, UserRole.ADMIN);
		if (status == QuoteRequestStatus.DRAFT) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "작성 중인 요청은 현황에 없습니다.");
		}
		requestService.closeExpired(null);
		return AdminPage.of(repository.findRequests(status, filter, size, (long) page * size), page, size,
			repository.countRequests(status, filter));
	}

	@Transactional
	public AdminQuoteRequestDetail request(Long adminId, Long requestId) {
		userService.requireRole(adminId, UserRole.ADMIN);
		requestService.closeExpired(null);
		return repository.findRequest(requestId)
			.map(request -> AdminQuoteRequestDetail.of(requestService.view(request),
				repository.findOffersOf(requestId, QuoteRequestService.now())))
			.orElseThrow(() -> new BusinessException(ErrorCode.QUOTE_NOT_FOUND));
	}

	@Transactional(readOnly = true)
	public AdminPage<AdminOfferSummary> offers(Long adminId, QuoteOfferState state, AdminQuoteFilter filter, int page,
		int size) {
		userService.requireRole(adminId, UserRole.ADMIN);
		LocalDateTime now = QuoteRequestService.now();
		return AdminPage.of(repository.findOffers(state, filter, now, size, (long) page * size), page, size,
			repository.countOffers(state, filter, now));
	}
}
