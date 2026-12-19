package com.naisa.domain.quote.service;

import java.time.LocalDateTime;
import java.util.List;

import com.naisa.domain.quote.domain.MatchAction;
import com.naisa.domain.quote.domain.MatchCloseReason;
import com.naisa.domain.quote.domain.MatchState;
import com.naisa.domain.quote.domain.MovingMatch;

/**
 * 매칭 상세. 요청자와 업체가 같은 형식을 보고, {@code actions}만 보는 사람이 지금 할 수 있는 일로 다르다.
 * 연락처·상세 주소·배치도는 담지 않는다(확정 당사자만 별도 경로로 읽는다). 업체에는 {@code projectId}도 null이다.
 */
public record MatchView(
	Long id,
	Long projectId,
	Long requestId,
	Long offerId,
	OfferCompany company,
	MatchOffer offer,
	MatchMove move,
	MatchState state,
	List<MatchAction> actions,
	MatchCancelRequest cancelRequest,
	LocalDateTime selectedAt,
	LocalDateTime confirmedAt,
	LocalDateTime startedAt,
	LocalDateTime completedAt,
	LocalDateTime closedAt,
	MatchCloseReason closeReason,
	String rejectReason,
	List<MatchEvent> history) {

	static MatchView of(MovingMatch match, Long projectId, String companyName, MatchOffer offer, MatchMove move,
		List<MatchAction> actions, List<MatchEvent> history) {
		return new MatchView(match.getId(), projectId, match.getRequestId(), match.getOfferId(),
			new OfferCompany(companyName, null), offer, move, match.getState(), actions, MatchCancelRequest.of(match), match.getSelectedAt(),
			match.getConfirmedAt(), match.getStartedAt(), match.getCompletedAt(), match.getClosedAt(),
			match.getCloseReason(), match.getRejectReason(), history);
	}
}
