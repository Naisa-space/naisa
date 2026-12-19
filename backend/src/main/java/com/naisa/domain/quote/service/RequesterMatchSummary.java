package com.naisa.domain.quote.service;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.naisa.domain.quote.domain.MatchCloseReason;
import com.naisa.domain.quote.domain.MatchState;

/** 요청자가 보는 매칭 목록 한 줄. 업체용({@link MatchSummary})에 프로젝트를 더했고 연락처·주소는 담지 않는다. */
public record RequesterMatchSummary(Long id, Long projectId, String projectName, Long requestId, MatchState state,
	String companyName, long totalWon, String fromRegion, String toRegion, LocalDate moveDate, String preferredTime,
	String moveType, LocalDateTime offerValidUntil, LocalDateTime selectedAt, LocalDateTime confirmedAt,
	LocalDateTime updatedAt, MatchCloseReason closeReason) {
}
