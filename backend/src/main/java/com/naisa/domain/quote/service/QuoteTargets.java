package com.naisa.domain.quote.service;

import java.util.List;

/**
 * 견적 요청을 받을 수 있는 업체. 기준은 출발지 지역(작업을 시작하는 곳)이며 지역 코드·이사 유형만 쓴다.
 * 이용 정지·휴업·미승인 업체와 그 지역을 서비스하지 않는 업체는 빠진다.
 */
public record QuoteTargets(String basis, String regionCode, String moveType, int count, List<Company> companies) {

	public static final String BASIS_ORIGIN = "ORIGIN_REGION";

	public record Company(Long id, String name) {
	}
}
