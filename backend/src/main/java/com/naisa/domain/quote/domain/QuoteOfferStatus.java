package com.naisa.domain.quote.domain;

/**
 * 저장하는 견적 상태. 업체가 아직 내지 않은 상태(원문 RECEIVED)는 행을 만들지 않고,
 * 모집 종료(원문 CLOSED)는 견적 요청의 상태로 본다. 철회는 되돌릴 수 없다.
 */
public enum QuoteOfferStatus {
	SUBMITTED,
	WITHDRAWN
}
