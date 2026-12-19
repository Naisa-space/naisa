package com.naisa.domain.quote.service;

import java.util.Collection;

/**
 * 받은 견적의 가격 통계. 최저·최고·평균을 모두 같은 집합(지금 유효한 견적의 확정 총액)에서 구한다.
 * 만료·철회한 견적과 조건부 추가 비용은 넣지 않는다. 유효한 견적이 없으면 개수만 0이고 금액은 null이다.
 * 평균은 원 단위로 반올림한다.
 */
public record OfferPriceStats(int validCount, Long minWon, Long maxWon, Long averageWon) {

	static OfferPriceStats of(Collection<Long> validTotals) {
		if (validTotals.isEmpty()) return new OfferPriceStats(0, null, null, null);
		var stats = validTotals.stream().mapToLong(Long::longValue).summaryStatistics();
		return new OfferPriceStats(validTotals.size(), stats.getMin(), stats.getMax(),
			Math.floorDiv(2 * stats.getSum() + stats.getCount(), 2 * stats.getCount()));
	}
}
