package com.naisa.domain.quote.domain;

import java.util.Arrays;
import java.util.List;

/** 당사자가 매칭에 할 수 있는 일. 서버 검사와 화면에 주는 허용 동작이 모두 이 표 하나를 쓴다. */
public enum MatchAction {
	CANCEL_SELECTION(MatchSide.REQUESTER, MatchState.PENDING, MatchState.CANCELLED),
	ACCEPT(MatchSide.COMPANY, MatchState.PENDING, MatchState.CONFIRMED),
	REJECT(MatchSide.COMPANY, MatchState.PENDING, MatchState.REJECTED),
	/** 확정 뒤 취소는 양측이 동의해야 한다. 어느 쪽이든 요청하고 상대가 답한다. */
	REQUEST_CANCEL(null, MatchState.CONFIRMED, MatchState.CANCEL_PENDING),
	ACCEPT_CANCEL(null, MatchState.CANCEL_PENDING, MatchState.CANCELLED),
	REJECT_CANCEL(null, MatchState.CANCEL_PENDING, MatchState.CONFIRMED),
	START(MatchSide.COMPANY, MatchState.CONFIRMED, MatchState.IN_PROGRESS),
	COMPLETE(MatchSide.COMPANY, MatchState.IN_PROGRESS, MatchState.COMPLETED);

	private final MatchSide side;
	private final MatchState from;
	private final MatchState to;

	MatchAction(MatchSide side, MatchState from, MatchState to) {
		this.side = side;
		this.from = from;
		this.to = to;
	}

	public MatchState to() {
		return to;
	}

	public boolean allowed(MovingMatch match, MatchSide actor) {
		if (match.getState() != from || (side != null && side != actor)) return false;
		return !answersCancel() || match.getCancelRequestedSide() != actor;
	}

	/** 같은 당사자가 이미 마친 동작인지. 응답을 못 받고 다시 보낸 요청에 지금 상태를 그대로 돌려줄 때 쓴다. */
	public boolean alreadyDone(MovingMatch match, MatchSide actor) {
		if (side != null && side != actor) return false;
		MatchState state = match.getState();
		MatchCloseReason reason = match.getCloseReason();
		return switch (this) {
			case CANCEL_SELECTION -> reason == MatchCloseReason.SELECTION_CANCELLED;
			case ACCEPT -> match.getConfirmedAt() != null && state != MatchState.CANCELLED;
			case REJECT -> state == MatchState.REJECTED;
			case REQUEST_CANCEL -> state == MatchState.CANCEL_PENDING && match.getCancelRequestedSide() == actor;
			case ACCEPT_CANCEL -> reason == MatchCloseReason.CANCEL_AGREED && match.getCancelRequestedSide() != actor;
			case REJECT_CANCEL -> state == MatchState.CONFIRMED && match.getCancelRejectedAt() != null
				&& match.getCancelRequestedSide() != actor;
			case START -> match.getStartedAt() != null;
			case COMPLETE -> state == MatchState.COMPLETED;
		};
	}

	public static List<MatchAction> allowedFor(MovingMatch match, MatchSide actor) {
		return Arrays.stream(values()).filter(action -> action.allowed(match, actor)).toList();
	}

	private boolean answersCancel() {
		return this == ACCEPT_CANCEL || this == REJECT_CANCEL;
	}
}
