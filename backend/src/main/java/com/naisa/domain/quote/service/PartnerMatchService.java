package com.naisa.domain.quote.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.service.PartnerAccessService;
import com.naisa.domain.quote.domain.MatchAction;
import com.naisa.domain.quote.domain.MatchSide;
import com.naisa.domain.quote.domain.MatchState;
import com.naisa.domain.quote.domain.MovingMatch;
import com.naisa.domain.quote.repository.MovingMatchRepository;
import com.naisa.domain.quote.repository.PartnerQuoteRequestRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 업체가 받은 매칭. 업체는 로그인한 회원으로만 정하고, 다른 업체의 매칭은 없는 것으로 답한다.
 * 이용이 정지된 업체는 조회를 포함한 모든 동작이 막힌다.
 */
@Service
@RequiredArgsConstructor
public class PartnerMatchService {

	private final PartnerAccessService accessService;
	private final MovingMatchRepository matchRepository;
	private final PartnerQuoteRequestRepository requestRepository;
	private final PartnerQuoteRequestService quoteRequestService;
	private final MatchLifecycle lifecycle;
	private final MatchViews matchViews;

	/** 상태를 비우면 이력 전체. 요청자 이름·연락처·주소는 목록에 담지 않는다. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MatchPage<MatchSummary> list(Long userId, List<MatchState> states, MatchSort sort, int page, int size) {
		Long companyId = accessService.requireOperable(userId).id();
		lifecycle.expireOverdue();
		return MatchPage.of(matchRepository.findAllOfCompany(companyId, states, sort, size, (long) page * size), page, size,
			matchRepository.countOfCompany(companyId, states));
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MatchView get(Long userId, Long matchId) {
		Long companyId = accessService.requireOperable(userId).id();
		lifecycle.expireOverdue();
		return matchViews.view(find(matchId, companyId), MatchSide.COMPANY);
	}

	/** 확정된 고객의 연락처와 상세 주소. 확정 전이거나 취소·거절된 매칭이면 403이다. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public RequesterContact contact(Long userId, Long matchId) {
		return matchViews.requesterContact(find(matchId, accessService.requireOperable(userId).id()));
	}

	/** 확정된 이사의 현장 배치도. 견적 요청을 게시할 때 고정한 배치이며, 첨부하지 않았으면 null */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public PartnerQuoteLayout layout(Long userId, Long matchId) {
		MovingMatch match = find(matchId, accessService.requireOperable(userId).id());
		matchViews.requireContactOpen(match);
		return quoteRequestService.pinnedLayout(requestRepository.findByIds(List.of(match.getRequestId())).getFirst());
	}

	/**
	 * 수락·거절처럼 매칭을 바꾸는 동작. 업체 → 요청 순서로 잠그고 그 뒤에 매칭을 다시 읽어 판단한다.
	 * 업체 행 잠금은 이용 정지와, 요청 행 잠금은 요청자의 취소·다른 매칭 동작과 한 줄로 세운다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MatchView act(Long userId, Long matchId, MatchAction action, String reason) {
		String text = QuoteInput.optionalText(reason, 255, "사유");
		Long companyId = accessService.lockOperable(userId).id();
		requestRepository.lock(find(matchId, companyId).getRequestId());
		lifecycle.apply(find(matchId, companyId), action, MatchSide.COMPANY, userId, text);
		return matchViews.view(find(matchId, companyId), MatchSide.COMPANY);
	}

	/** 이 업체를 고른 요청자의 회원 ID. 신고 대상을 정할 때 쓴다. 다른 업체의 매칭이면 404다. */
	@Transactional(readOnly = true)
	public Long requesterOf(Long userId, Long matchId) {
		return find(matchId, accessService.requireOperable(userId).id()).getSelectedBy();
	}

	private MovingMatch find(Long matchId, Long companyId) {
		return matchRepository.findOfCompany(matchId, companyId)
			.orElseThrow(() -> new BusinessException(ErrorCode.MATCH_NOT_FOUND));
	}
}
