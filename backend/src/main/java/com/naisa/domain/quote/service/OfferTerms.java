package com.naisa.domain.quote.service;

import java.util.List;

import com.naisa.domain.quote.domain.OfferCost;
import com.naisa.domain.quote.domain.OfferCostKind;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/** 총액에 포함된 부가 서비스와, 조건이 생길 때만 받는 추가 비용. 조건부 비용은 발생 조건을 꼭 적는다. */
public record OfferTerms(List<String> includedServices, List<Conditional> conditionalExtras) {

	static final int CONDITION_MAX = 200;

	public record Conditional(String name, long amountWon, String condition) {
	}

	OfferTerms validated() {
		// 코드 검증은 견적 요청의 부가 서비스와 같은 규칙을 쓴다. 저장 순서에 흔들리지 않게 코드순으로 둔다.
		List<String> services = new QuoteServiceSelection(null, includedServices).validated().serviceOptions()
			.stream().sorted().toList();
		List<Conditional> extras = conditionalExtras == null ? List.of() : conditionalExtras;
		if (extras.size() > OfferPrice.MAX_LINES) {
			throw new BusinessException(ErrorCode.INVALID_INPUT,
				"조건부 추가 비용은 " + OfferPrice.MAX_LINES + "개까지 적을 수 있습니다.");
		}
		return new OfferTerms(services, extras.stream().map(extra -> {
			OfferPrice.requireAmount(extra.amountWon(), "조건부 추가 비용 금액");
			return new Conditional(OfferPrice.requireText(extra.name(), OfferPrice.NAME_MAX, "조건부 추가 비용 이름"),
				extra.amountWon(), OfferPrice.requireText(extra.condition(), CONDITION_MAX, "추가 비용 발생 조건"));
		}).toList());
	}

	List<OfferCost> toCosts() {
		return conditionalExtras.stream().map(extra -> new OfferCost(OfferCostKind.CONDITIONAL, extra.name(),
			extra.amountWon(), extra.condition())).toList();
	}

	static OfferTerms of(List<String> services, List<OfferCost> costs) {
		return new OfferTerms(services, costs.stream().filter(cost -> cost.kind() == OfferCostKind.CONDITIONAL)
			.map(cost -> new Conditional(cost.name(), cost.amountWon(), cost.conditionText())).toList());
	}
}
