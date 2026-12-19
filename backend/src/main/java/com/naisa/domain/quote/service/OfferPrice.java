package com.naisa.domain.quote.service;

import java.util.ArrayList;
import java.util.List;

import com.naisa.domain.quote.domain.OfferCost;
import com.naisa.domain.quote.domain.OfferCostKind;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/**
 * 견적의 확정 금액. 비교에 쓰는 총액 = 기본 비용 + 상세 항목 합 + 확정 추가 비용 합.
 * 조건부 추가 비용은 견적 조건에 따로 두고 총액에 넣지 않는다.
 */
public record OfferPrice(long baseWon, List<Line> details, List<Line> fixedExtras) {

	/** 금액 하나의 상한(10억 원). 항목 수 상한과 함께 합이 long을 넘지 않게 한다. */
	static final long MAX_WON = 1_000_000_000L;
	static final int MAX_LINES = 20;
	static final int NAME_MAX = 50;

	public record Line(String name, long amountWon) {
	}

	OfferPrice validated() {
		requireAmount(baseWon, "기본 비용");
		return new OfferPrice(baseWon, lines(details, "상세 항목"), lines(fixedExtras, "확정 추가 비용"));
	}

	public long totalWon() {
		return baseWon + sum(details) + sum(fixedExtras);
	}

	/** 업체가 화면에서 확인한 총액과 서버 계산이 다르면 저장하지 않는다. */
	void requireTotal(long expectedWon) {
		if (expectedWon != totalWon()) {
			throw new BusinessException(ErrorCode.OFFER_TOTAL_MISMATCH,
				"총액이 기본 비용·상세 항목·확정 추가 비용의 합(" + totalWon() + "원)과 다릅니다.");
		}
	}

	List<OfferCost> toCosts() {
		List<OfferCost> costs = new ArrayList<>();
		details.forEach(line -> costs.add(new OfferCost(OfferCostKind.DETAIL, line.name(), line.amountWon(), null)));
		fixedExtras.forEach(line -> costs.add(new OfferCost(OfferCostKind.FIXED_EXTRA, line.name(), line.amountWon(), null)));
		return costs;
	}

	static OfferPrice of(long baseWon, List<OfferCost> costs) {
		return new OfferPrice(baseWon, linesOf(costs, OfferCostKind.DETAIL), linesOf(costs, OfferCostKind.FIXED_EXTRA));
	}

	static void requireAmount(long won, String field) {
		if (won < 1 || won > MAX_WON) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, field + "은(는) 1원 이상 10억 원 이하여야 합니다.");
		}
	}

	static String requireText(String value, int max, String field) {
		String text = QuoteInput.optionalText(value, max, field);
		if (text == null) throw new BusinessException(ErrorCode.INVALID_INPUT, field + "을(를) 입력해 주세요.");
		return text;
	}

	private static List<Line> lines(List<Line> lines, String field) {
		if (lines == null) return List.of();
		if (lines.size() > MAX_LINES) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, field + "은(는) " + MAX_LINES + "개까지 적을 수 있습니다.");
		}
		return lines.stream().map(line -> {
			requireAmount(line.amountWon(), field + " 금액");
			return new Line(requireText(line.name(), NAME_MAX, field + " 이름"), line.amountWon());
		}).toList();
	}

	private static long sum(List<Line> lines) {
		return lines.stream().mapToLong(Line::amountWon).sum();
	}

	private static List<Line> linesOf(List<OfferCost> costs, OfferCostKind kind) {
		return costs.stream().filter(cost -> cost.kind() == kind)
			.map(cost -> new Line(cost.name(), cost.amountWon())).toList();
	}
}
