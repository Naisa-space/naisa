package com.naisa.domain.quote.domain;

/** 매칭이 이사 완료 없이 끝난 이유 */
public enum MatchCloseReason {
	/** 업체가 거절했다 */
	REJECTED,
	/** 요청자가 확정 전에 선택을 취소했다 */
	SELECTION_CANCELLED,
	/** 요청자가 견적 요청 자체를 취소했다 */
	REQUEST_CANCELLED,
	/** 업체가 답하기 전에 견적을 철회했다 */
	OFFER_WITHDRAWN,
	/** 업체가 답하기 전에 선택한 견적의 유효기간이 지났다 */
	OFFER_EXPIRED,
	/** 확정 뒤 양측이 취소에 동의했다 */
	CANCEL_AGREED
}
