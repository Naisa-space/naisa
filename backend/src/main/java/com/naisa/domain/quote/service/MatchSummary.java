package com.naisa.domain.quote.service;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.naisa.domain.quote.domain.MatchCloseReason;
import com.naisa.domain.quote.domain.MatchState;

/** 매칭 목록 한 줄. 이름·연락처·주소 같은 개인 정보는 담지 않고 지역은 시·도까지만 준다. */
public record MatchSummary(Long id, Long requestId, MatchState state, String companyName, long totalWon,
	String fromRegion, String toRegion, LocalDate moveDate, String preferredTime, String moveType,
	LocalDateTime offerValidUntil, LocalDateTime selectedAt, LocalDateTime confirmedAt, LocalDateTime updatedAt,
	MatchCloseReason closeReason) {
}
