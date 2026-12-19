package com.naisa.domain.quote.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.service.PartnerAccessService;
import com.naisa.domain.quote.domain.MatchSide;
import com.naisa.domain.quote.domain.MatchState;
import com.naisa.domain.quote.domain.MovingMatch;
import com.naisa.domain.quote.repository.MovingMatchRepository;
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
	private final MatchViews matchViews;

	/** 상태를 비우면 이력 전체. 요청자 이름·연락처·주소는 목록에 담지 않는다. */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MatchPage<MatchSummary> list(Long userId, List<MatchState> states, MatchSort sort, int page, int size) {
		Long companyId = accessService.requireOperable(userId).id();
		return MatchPage.of(matchRepository.findAllOfCompany(companyId, states, sort, size, (long) page * size), page, size,
			matchRepository.countOfCompany(companyId, states));
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public MatchView get(Long userId, Long matchId) {
		return matchViews.view(find(matchId, accessService.requireOperable(userId).id()), MatchSide.COMPANY);
	}

	private MovingMatch find(Long matchId, Long companyId) {
		return matchRepository.findOfCompany(matchId, companyId)
			.orElseThrow(() -> new BusinessException(ErrorCode.MATCH_NOT_FOUND));
	}
}
