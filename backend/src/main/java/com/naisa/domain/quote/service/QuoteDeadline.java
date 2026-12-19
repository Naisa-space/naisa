package com.naisa.domain.quote.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;

/**
 * 견적 모집 마감 시각(UTC로 저장). 게시 후 72시간과 이사 전날 18:00(KST) 중 이른 때다.
 * 업체가 견적을 낼 시간을 두기 위해 마감은 게시 후 최소 12시간 뒤여야 한다(아니면 게시를 거부).
 */
final class QuoteDeadline {

	static final long MAX_OPEN_HOURS = 72;
	static final long MIN_OPEN_HOURS = 12;
	static final LocalTime CUTOFF_KST = LocalTime.of(18, 0);

	private QuoteDeadline() {
	}

	static LocalDateTime closesAt(LocalDateTime publishedAtUtc, LocalDate moveDate) {
		LocalDateTime byOpenWindow = publishedAtUtc.plusHours(MAX_OPEN_HOURS);
		LocalDateTime dayBeforeMove = moveDate.minusDays(1).atTime(CUTOFF_KST)
			.atZone(QuoteSchedule.KST).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
		return byOpenWindow.isBefore(dayBeforeMove) ? byOpenWindow : dayBeforeMove;
	}
}
