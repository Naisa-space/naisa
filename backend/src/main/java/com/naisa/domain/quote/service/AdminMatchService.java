package com.naisa.domain.quote.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.admin.service.AdminPage;
import com.naisa.domain.quote.domain.MatchState;
import com.naisa.domain.quote.domain.MovingMatch;
import com.naisa.domain.quote.repository.AdminMatchRepository;
import com.naisa.domain.quote.repository.MovingMatchRepository;
import com.naisa.domain.user.domain.UserRole;
import com.naisa.domain.user.service.UserService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/** 관리자의 이사 매칭 현황. 조회만 하고 당사자 대신 매칭을 바꾸는 동작은 두지 않는다. */
@Service
@RequiredArgsConstructor
public class AdminMatchService {

	private final UserService userService;
	private final AdminMatchRepository repository;
	private final MovingMatchRepository matchRepository;
	private final MatchLifecycle lifecycle;

	/** 상태를 비우면 전체 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public AdminPage<AdminMatchSummary> list(Long adminId, List<MatchState> states, AdminMatchBasis basis,
		AdminQuoteFilter filter, int page, int size) {
		userService.requireRole(adminId, UserRole.ADMIN);
		lifecycle.expireOverdue();
		return AdminPage.of(repository.findAll(states, basis, filter, size, (long) page * size), page, size,
			repository.count(states, basis, filter));
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public AdminMatchDetail get(Long adminId, Long matchId) {
		userService.requireRole(adminId, UserRole.ADMIN);
		lifecycle.expireOverdue();
		MovingMatch match = repository.find(matchId)
			.orElseThrow(() -> new BusinessException(ErrorCode.MATCH_NOT_FOUND));
		return new AdminMatchDetail(repository.findSummary(matchId).orElseThrow(), MatchCancelRequest.of(match),
			match.getRejectReason(), matchRepository.findEvents(matchId));
	}
}
