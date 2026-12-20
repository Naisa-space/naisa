package com.naisa.domain.operation.service;

import java.time.LocalDate;

/**
 * 기간 안에 일어난 사건의 수. 사건마다 기준 시각이 다르므로 같은 매칭이 확정과 취소에 모두 들어갈 수 있다.
 * 기준은 관리자 목록의 같은 기간 조건과 같다(docs/07_API_SPEC.md 21단계).
 */
public record OperationStats(LocalDate from, LocalDate to, Counts counts, long openReports) {

	/**
	 * @param requestsPublished 게시 시각. 지금 상태와 관계없다
	 * @param offersSubmitted 첫 제출 시각. 수정은 세지 않고 만료·철회한 견적도 들어간다
	 * @param matchesConfirmed 업체가 수락한 시각. 뒤에 취소·완료된 매칭도 들어간다
	 * @param matchesCompleted 이사 완료 시각
	 * @param matchesCancelled CANCELLED로 끝난 시각(확정 전 선택 취소 포함, 거절·만료 제외)
	 * @param reportsReceived 접수 시각
	 * @param reportsHandled 처리 시각(조치·기각)
	 */
	public record Counts(long requestsPublished, long offersSubmitted, long matchesConfirmed, long matchesCompleted,
		long matchesCancelled, long reportsReceived, long reportsHandled) {
	}
}
