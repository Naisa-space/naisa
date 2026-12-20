package com.naisa.domain.report.domain;

/** 신고 사유 */
public enum ReportReason {
	/** 사기·금전 요구 */
	FRAUD,
	/** 사실과 다른 정보 */
	FALSE_INFORMATION,
	/** 약속 불이행·연락 두절 */
	NO_SHOW,
	/** 욕설·괴롭힘 */
	ABUSE,
	/** 개인정보 노출 */
	PRIVACY,
	/** 광고·도배 */
	SPAM,
	/** 그 밖의 사유. 내용을 꼭 적는다 */
	OTHER
}
