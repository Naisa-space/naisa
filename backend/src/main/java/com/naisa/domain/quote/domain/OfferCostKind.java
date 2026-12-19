package com.naisa.domain.quote.domain;

/** 기본 비용 말고 견적에 적는 비용의 종류 */
public enum OfferCostKind {
	/** 상세 항목: 포장·분해 조립처럼 기본 비용과 따로 값을 매긴 작업. 총액에 더한다. */
	DETAIL,
	/** 확정 추가 비용: 이 요청 조건에서 반드시 붙는 할증(계단 운반, 주말 등). 총액에 더한다. */
	FIXED_EXTRA,
	/** 조건부 추가 비용: 적어 둔 조건이 생길 때만 받는다. 총액에 더하지 않고 따로 보여 준다. */
	CONDITIONAL
}
