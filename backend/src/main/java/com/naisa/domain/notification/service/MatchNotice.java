package com.naisa.domain.notification.service;

import static java.util.Map.entry;

import java.util.Map;

import com.naisa.domain.notification.domain.NotificationType;
import com.naisa.domain.quote.domain.MatchAction;
import com.naisa.domain.quote.domain.MatchChanged;
import com.naisa.domain.quote.domain.MatchCloseReason;

/** 매칭 변경 하나를 알리는 종류와 덧붙일 설명. 같은 종류라도 끝난 이유가 다르면 설명으로 구분한다. */
record MatchNotice(NotificationType type, String note) {

	private static final Map<String, MatchNotice> NOTICES = Map.ofEntries(
		entry(MatchChanged.SELECT, new MatchNotice(NotificationType.MATCH_REQUESTED, "견적 유효기간 안에 답해 주세요.")),
		entry(MatchAction.ACCEPT.name(), new MatchNotice(NotificationType.MATCH_ACCEPTED, "이사가 확정됐어요.")),
		entry(MatchAction.REJECT.name(), new MatchNotice(NotificationType.MATCH_REJECTED, "다른 견적을 선택할 수 있어요.")),
		entry(MatchAction.CANCEL_SELECTION.name(),
			new MatchNotice(NotificationType.MATCH_CANCELLED, "요청자가 선택을 취소했어요.")),
		entry(MatchCloseReason.REQUEST_CANCELLED.name(),
			new MatchNotice(NotificationType.MATCH_CANCELLED, "요청자가 견적 요청을 취소했어요.")),
		entry(MatchCloseReason.OFFER_WITHDRAWN.name(),
			new MatchNotice(NotificationType.MATCH_CANCELLED, "업체가 견적을 철회했어요.")),
		entry(MatchCloseReason.OFFER_EXPIRED.name(),
			new MatchNotice(NotificationType.MATCH_EXPIRED, "답을 받기 전에 견적 유효기간이 지났어요.")),
		entry(MatchAction.REQUEST_CANCEL.name(),
			new MatchNotice(NotificationType.MATCH_CANCEL_REQUESTED, "사유를 확인하고 답해 주세요.")),
		entry(MatchAction.ACCEPT_CANCEL.name(),
			new MatchNotice(NotificationType.MATCH_CANCELLED, "상대가 취소에 동의했어요.")),
		entry(MatchAction.REJECT_CANCEL.name(),
			new MatchNotice(NotificationType.MATCH_CANCEL_REJECTED, "확정된 일정이 그대로 유지돼요.")),
		entry(MatchAction.START.name(), new MatchNotice(NotificationType.MATCH_STARTED, "")),
		entry(MatchAction.COMPLETE.name(), new MatchNotice(NotificationType.MATCH_COMPLETED, "")));

	static MatchNotice of(MatchChanged event) {
		return NOTICES.get(event.type());
	}

	/** 앞부분(업체 이름이나 이사 개요)에 설명을 붙인다. */
	String body(String subject) {
		return note.isEmpty() ? subject : subject + " · " + note;
	}
}
