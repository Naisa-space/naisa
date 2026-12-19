package com.naisa.domain.quote.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.naisa.domain.quote.domain.OfferCost;
import com.naisa.domain.quote.domain.QuoteOffer;
import com.naisa.domain.quote.domain.VehicleSize;

/** 업체가 적는 견적 내용 전체. 제출과 수정이 같은 내용을 통째로 받는다. 유효기간은 한국 날짜다. */
public record OfferContent(OfferPrice price, OfferTransport transport, OfferTerms terms, LocalDate validUntilDate) {

	/** 형식을 확인하고 정리한다. 유효기간 범위는 요청의 이사일을 알아야 해 저장할 때 본다. */
	OfferContent normalized() {
		return new OfferContent(price.validated(), transport.validated(), terms.validated(), validUntilDate);
	}

	List<OfferCost> costs() {
		List<OfferCost> costs = new ArrayList<>(price.toCosts());
		costs.addAll(terms.toCosts());
		return costs;
	}

	static OfferContent of(QuoteOffer offer, List<OfferCost> costs, List<String> services) {
		return new OfferContent(OfferPrice.of(offer.baseWon(), costs),
			new OfferTransport(VehicleSize.valueOf(offer.vehicleSize()), offer.vehicleCount(), offer.crewCount()),
			OfferTerms.of(services, costs), OfferValidity.toDate(offer.validUntil()));
	}
}
