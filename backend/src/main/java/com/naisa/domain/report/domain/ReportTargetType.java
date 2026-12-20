package com.naisa.domain.report.domain;

/** 신고 대상 */
public enum ReportTargetType {
	/** 매칭된 요청자. 확정 여부와 관계없이 선택받은 업체가 매칭으로 신고한다 */
	MEMBER,
	/** 승인된 이사업체 */
	COMPANY,
	/** 공개된 업체 리뷰 */
	REVIEW
}
