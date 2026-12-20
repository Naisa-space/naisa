package com.naisa.domain.quote.service;

import com.naisa.domain.admin.service.AdminPeriod;

/**
 * 관리자 견적·매칭 목록의 공통 조건. 비운 조건은 보지 않는다.
 * {@code q}는 업체명 부분 일치이고, 숫자만 적으면 {@code number}로 번호(ID)도 함께 찾는다.
 */
public record AdminQuoteFilter(Long companyId, String q, Long number, AdminPeriod period) {

	public static AdminQuoteFilter of(Long companyId, String keyword, AdminPeriod period) {
		String q = keyword == null || keyword.isBlank() ? null : keyword.strip();
		return new AdminQuoteFilter(companyId, q, q != null && q.matches("\\d{1,18}") ? Long.valueOf(q) : null, period);
	}
}
