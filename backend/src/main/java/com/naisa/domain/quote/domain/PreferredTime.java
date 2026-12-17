package com.naisa.domain.quote.domain;

/** 희망 작업 시간대(KST). 정확한 시각은 업체와 매칭 뒤 정한다. */
public enum PreferredTime {
	/** 오전(08~12시) */
	MORNING,
	/** 오후(12~18시) */
	AFTERNOON,
	/** 시간 무관 */
	FLEXIBLE
}
