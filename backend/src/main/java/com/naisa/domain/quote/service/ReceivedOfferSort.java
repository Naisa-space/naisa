package com.naisa.domain.quote.service;

import static java.util.Comparator.comparing;
import static java.util.Comparator.naturalOrder;
import static java.util.Comparator.nullsLast;
import static java.util.Comparator.reverseOrder;

import java.util.Comparator;

/**
 * 받은 견적 정렬. 어떤 기준이든 고를 수 있는 견적이 먼저 오도록 매칭 확정 → 유효 → 만료 → 마감 → 철회로 먼저 나눈다. 값이 같으면 낮은 총액 → 먼저 제출 → 작은 ID 순으로 정해 조회할 때마다 순서가 흔들리지 않는다.
 */
public enum ReceivedOfferSort {
	/** 확정 총액이 낮은 순 */
	PRICE(comparing(ReceivedOfferSummary::totalWon)),
	/** 최근에 제출한 순 */
	SUBMITTED(comparing(ReceivedOfferSummary::submittedAt, reverseOrder())),
	/** 업체 평점이 높은 순. 평점 없는 업체는 뒤로 보낸다. */
	RATING(comparing(offer -> offer.company().rating(), nullsLast(reverseOrder())));

	private final Comparator<ReceivedOfferSummary> order;

	ReceivedOfferSort(Comparator<ReceivedOfferSummary> key) {
		this.order = comparing(ReceivedOfferSummary::state).thenComparing(key).thenComparing(ReceivedOfferSummary::totalWon)
			.thenComparing(ReceivedOfferSummary::submittedAt).thenComparing(ReceivedOfferSummary::id, naturalOrder());
	}

	Comparator<ReceivedOfferSummary> order() {
		return order;
	}
}
