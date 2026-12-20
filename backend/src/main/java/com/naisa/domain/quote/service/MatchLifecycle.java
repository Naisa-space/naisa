package com.naisa.domain.quote.service;

import java.time.LocalDateTime;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.naisa.domain.quote.domain.MatchAction;
import com.naisa.domain.quote.domain.MatchChanged;
import com.naisa.domain.quote.domain.MatchCloseReason;
import com.naisa.domain.quote.domain.MatchSide;
import com.naisa.domain.quote.domain.MatchState;
import com.naisa.domain.quote.domain.MoveOutline;
import com.naisa.domain.quote.domain.MovingMatch;
import com.naisa.domain.quote.repository.MovingMatchRepository;
import com.naisa.domain.quote.repository.MovingMatchRepository.EventRow;
import com.naisa.domain.quote.repository.QuoteOfferRepository;
import com.naisa.domain.quote.repository.QuoteRequestRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 매칭 상태를 바꾸는 유일한 곳. 부르는 쪽이 견적 요청 행을 잠근 뒤 다시 읽은 매칭을 넘긴다.
 * 허용 여부는 {@link MatchAction}이 정하고, UPDATE도 이전 상태를 조건으로 걸어 한 번만 바뀐다.
 */
@Component
@RequiredArgsConstructor
class MatchLifecycle {

	private final MovingMatchRepository matchRepository;
	private final QuoteRequestRepository requestRepository;
	private final QuoteOfferRepository offerRepository;
	private final ApplicationEventPublisher events;

	/**
	 * 이미 마친 동작을 다시 보내면 아무것도 바꾸지 않는다. 지금 상태에서 할 수 없는 동작이면 409다.
	 * 상태·이력·견적 요청 변경은 부르는 쪽 트랜잭션에서 함께 저장된다.
	 */
	void apply(MovingMatch match, MatchAction action, MatchSide side, Long userId, String reason) {
		if (!action.allowed(match, side)) {
			if (action.alreadyDone(match, side)) return;
			throw conflict();
		}
		LocalDateTime now = QuoteRequestService.now();
		Long id = match.getId();
		int changed = switch (action) {
			case ACCEPT -> confirm(match, now);
			case REJECT -> matchRepository.closePending(id, MatchState.REJECTED, MatchCloseReason.REJECTED, reason, now);
			case CANCEL_SELECTION -> matchRepository.closePending(id, MatchState.CANCELLED,
				MatchCloseReason.SELECTION_CANCELLED, null, now);
			case REQUEST_CANCEL -> matchRepository.requestCancel(id, side, userId, requireReason(reason), now);
			case ACCEPT_CANCEL -> approveCancel(match, userId, now);
			case REJECT_CANCEL -> matchRepository.rejectCancel(id, now);
			case START -> matchRepository.start(id, now);
			case COMPLETE -> matchRepository.complete(id, now);
		};
		if (changed != 1) throw conflict();
		record(match, action.name(), action.to(), side, userId, reason, now);
	}

	/** 요청자가 새 매칭을 만들었다. 매칭을 저장한 트랜잭션에서 부른다. */
	void recordSelection(MovingMatch match, Long userId, LocalDateTime now) {
		record(match, MatchChanged.SELECT, MatchState.PENDING, MatchSide.REQUESTER, userId, null, now);
	}

	/** 이력을 남기고 같은 트랜잭션에서 알린다. 이력 한 건이 변경 한 번이라 알림의 중복 기준이 된다. */
	private void record(MovingMatch match, String type, MatchState state, MatchSide side, Long userId, String reason,
		LocalDateTime now) {
		EventRow row = new EventRow(match.getId(), type, state, side, userId, reason, now);
		matchRepository.insertEvent(row);
		MoveOutline move = MoveOutline.of(
			requestRepository.find(match.getProjectId(), match.getRequestId()).orElseThrow());
		events.publishEvent(new MatchChanged(row.id, type, match.getId(), match.getProjectId(), match.getCompanyId(), side,
			move));
	}

	/**
	 * 취소 확정: 매칭과 요청을 끝낸다. 다른 업체는 이미 마감 통보를 받았으므로 되살리지 않고, 요청자가 재요청으로 다시 모집한다.
	 */
	private int approveCancel(MovingMatch match, Long userId, LocalDateTime now) {
		if (matchRepository.approveCancel(match.getId(), userId, now) != 1
			|| requestRepository.cancelMatched(match.getRequestId(), match.getCancelReason(), now) != 1) {
			return 0;
		}
		return offerRepository.closeMatched(match.getOfferId(), now);
	}

	private static String requireReason(String reason) {
		if (reason == null) throw new BusinessException(ErrorCode.INVALID_INPUT, "취소 사유를 입력해 주세요.");
		return reason;
	}

	/** 유효기간이 지난 선택을 끝낸다. 다른 잠금을 잡기 전이나 조회 전에 부른다. */
	void expireOverdue() {
		LocalDateTime now = QuoteRequestService.now();
		for (MovingMatch match : matchRepository.findOverdue(now)) {
			end(match, MatchState.EXPIRED, MatchCloseReason.OFFER_EXPIRED, null, null, now);
		}
	}

	/** 업체가 선택된 견적을 철회했다. 요청 행을 잠근 뒤 부른다. */
	void endByWithdrawal(Long requestId, Long offerId, Long userId, LocalDateTime now) {
		matchRepository.findPending(requestId).filter(match -> match.getOfferId().equals(offerId)).ifPresent(match ->
			end(match, MatchState.EXPIRED, MatchCloseReason.OFFER_WITHDRAWN, MatchSide.COMPANY, userId, now));
	}

	/** 요청자가 견적 요청을 취소했다. 요청 행을 잠근 뒤 부른다. */
	void endByRequestCancel(Long requestId, Long userId, LocalDateTime now) {
		matchRepository.findPending(requestId).ifPresent(match ->
			end(match, MatchState.CANCELLED, MatchCloseReason.REQUEST_CANCELLED, MatchSide.REQUESTER, userId, now));
	}

	/** 새 견적 요청을 만들거나 게시할 수 있는지. 진행 중이거나 완료한 매칭이 있으면 409다. */
	void requireNoMatch(Long projectId) {
		LocalDateTime now = QuoteRequestService.now();
		matchRepository.findOccupying(projectId)
			.filter(match -> match.getState() != MatchState.PENDING || !match.getOfferValidUntil().isBefore(now))
			.ifPresent(match -> {
				throw new BusinessException(ErrorCode.MATCH_ACTIVE_EXISTS);
			});
	}

	private void end(MovingMatch match, MatchState to, MatchCloseReason reason, MatchSide side, Long userId,
		LocalDateTime now) {
		if (matchRepository.closePending(match.getId(), to, reason, null, now) == 1) {
			record(match, reason.name(), to, side, userId, null, now);
		}
	}

	/** 확정: 매칭·요청·선택된 견적을 확정하고 나머지 견적을 마감한다. 하나라도 어긋나면 모두 되돌린다. */
	private int confirm(MovingMatch match, LocalDateTime now) {
		if (matchRepository.confirm(match.getId(), now) != 1 || requestRepository.match(match.getRequestId(), now) != 1
			|| offerRepository.match(match.getOfferId(), now) != 1) {
			return 0;
		}
		offerRepository.closeRemaining(match.getRequestId(), now);
		return 1;
	}

	private static BusinessException conflict() {
		return new BusinessException(ErrorCode.MATCH_STATE_CONFLICT);
	}
}
