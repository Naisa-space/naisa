package com.naisa.domain.quote.service;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.naisa.domain.quote.domain.QuoteRequestStatus;

/**
 * 관리자 견적 요청 목록의 한 줄. 요청자·프로젝트 이름·주소·요청 사항은 담지 않고 지역은 시·도까지만 준다.
 * {@code offerCount}는 받은 견적 전체(만료·철회 포함)다.
 */
public record AdminQuoteRequestSummary(Long id, QuoteRequestStatus status, String fromRegion, String toRegion,
	LocalDate moveDate, String preferredTime, String moveType, long offerCount, LocalDateTime publishedAt,
	LocalDateTime closesAt, LocalDateTime cancelledAt) {
}
