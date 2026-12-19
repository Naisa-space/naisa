package com.naisa.domain.quote.domain;

/** 조회 시점에 계산한 견적 상태. 만료는 저장하지 않고 유효기간으로 판단한다. 선언 순서가 받은 견적의 표시 순서다. */
public enum QuoteOfferState {
	/** 매칭이 확정된 견적. 유효기간이 지나도 그대로다 */
	MATCHED,
	/** 끝나지 않았고 유효기간이 남았다 */
	VALID,
	/** 유효기간이 지났다 */
	EXPIRED,
	/** 다른 업체와 매칭이 확정돼 마감됐다 */
	CLOSED,
	WITHDRAWN
}
