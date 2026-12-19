package com.naisa.domain.quote.service;

import java.time.LocalDateTime;

import com.naisa.domain.quote.domain.MatchSide;
import com.naisa.domain.quote.domain.MatchState;
import com.naisa.domain.quote.domain.MovingMatch;

/** 확정 뒤의 마지막 취소 요청과 그 결과 */
public record MatchCancelRequest(MatchSide requestedBy, Status status, String reason, LocalDateTime requestedAt) {

	public enum Status {
		/** 상대의 답을 기다린다 */
		PENDING,
		ACCEPTED,
		REJECTED
	}

	/** 취소를 요청한 적이 없으면 null */
	static MatchCancelRequest of(MovingMatch match) {
		if (match.getCancelRequestedSide() == null) return null;
		Status status = match.getState() == MatchState.CANCEL_PENDING ? Status.PENDING
			: match.getCancelRejectedAt() != null ? Status.REJECTED : Status.ACCEPTED;
		return new MatchCancelRequest(match.getCancelRequestedSide(), status, match.getCancelReason(),
			match.getCancelRequestedAt());
	}
}
