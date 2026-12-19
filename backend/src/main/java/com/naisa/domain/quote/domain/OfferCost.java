package com.naisa.domain.quote.domain;

/** 견적 비용 항목 하나. {@code conditionText}는 조건부 추가 비용에만 있다. */
public record OfferCost(OfferCostKind kind, String name, long amountWon, String conditionText) {
}
