package com.naisa.domain.quote.service;

/** 요청자의 업체 선택. {@code offerRevision}은 화면에서 금액과 조건을 확인한 견적 버전이다. */
public record MatchSelection(String selectKey, Long offerId, int offerRevision) {
}
