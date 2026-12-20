package com.naisa.domain.quote.service;

/**
 * 관리자 매칭 목록의 기간 기준. 고른 사건이 일어난 매칭만 찾는다.
 * CONFIRMED·COMPLETED·CANCELLED는 운영 통계의 확정·완료·취소 수와 같은 집합이다.
 */
public enum AdminMatchBasis {
	/** 요청자가 업체를 고른 시각(모든 매칭) */
	SELECTED,
	/** 업체가 수락한 시각. 확정 뒤 취소·완료된 매칭도 들어간다 */
	CONFIRMED,
	/** 이사를 마친 시각 */
	COMPLETED,
	/** 취소로 끝난 시각(상태가 CANCELLED인 매칭). 거절·만료는 들어가지 않는다 */
	CANCELLED
}
