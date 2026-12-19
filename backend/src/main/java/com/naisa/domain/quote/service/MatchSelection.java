package com.naisa.domain.quote.service;

/**
 * 요청자의 업체 선택. {@code offerRevision}은 화면에서 금액과 조건을 확인한 견적 버전이다.
 * 연락처는 매칭이 확정된 업체에게만 알린다.
 */
public record MatchSelection(String selectKey, Long offerId, int offerRevision, String contactName, String contactPhone) {
}
