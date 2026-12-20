package com.naisa.domain.quote.service;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.naisa.domain.quote.domain.MatchCloseReason;
import com.naisa.domain.quote.domain.MatchState;

/** 관리자 매칭 목록의 한 줄. 요청자·프로젝트 이름·연락처·주소는 담지 않고 지역은 시·도까지만 준다. */
public record AdminMatchSummary(Long id, Long requestId, Long offerId, Long companyId, String companyName,
	MatchState state, long totalWon, String fromRegion, String toRegion, LocalDate moveDate, String moveType,
	LocalDateTime selectedAt, LocalDateTime confirmedAt, LocalDateTime startedAt, LocalDateTime completedAt,
	LocalDateTime closedAt, MatchCloseReason closeReason, LocalDateTime updatedAt) {
}
