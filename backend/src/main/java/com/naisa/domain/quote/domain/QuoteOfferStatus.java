package com.naisa.domain.quote.domain;

/**
 * 저장하는 견적 상태. 업체가 아직 내지 않은 상태(원문 RECEIVED)는 행을 만들지 않는다.
 * SUBMITTED에서만 다른 상태로 바뀌고 나머지는 되돌릴 수 없다. 단, 확정한 매칭이 취소되면 MATCHED도 CLOSED가 된다.
 */
public enum QuoteOfferStatus {
	SUBMITTED,
	/** 매칭이 확정된 견적 */
	MATCHED,
	/** 다른 업체와 확정됐거나 확정한 매칭이 취소돼 끝난 견적 */
	CLOSED,
	WITHDRAWN
}
