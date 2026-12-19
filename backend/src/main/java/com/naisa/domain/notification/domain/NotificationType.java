package com.naisa.domain.notification.domain;

/** 서비스 알림의 종류. 제목은 종류마다 하나이고, 업체 이름·이사 지역 같은 내용은 본문에 둔다. */
public enum NotificationType {
	QUOTE_REQUEST_RECEIVED("새 견적 요청이 도착했어요"),
	QUOTE_REQUEST_CLOSED("견적 모집이 마감됐어요"),
	OFFER_RECEIVED("새 견적이 도착했어요"),
	OFFER_EXPIRED("견적 유효기간이 지났어요"),
	MATCH_REQUESTED("매칭 요청이 도착했어요"),
	MATCH_ACCEPTED("업체가 매칭을 수락했어요"),
	MATCH_REJECTED("업체가 매칭을 거절했어요"),
	MATCH_CANCEL_REQUESTED("매칭 취소 요청이 왔어요"),
	MATCH_CANCEL_REJECTED("매칭 취소 요청이 거절됐어요"),
	MATCH_CANCELLED("매칭이 취소됐어요"),
	MATCH_EXPIRED("매칭 요청이 만료됐어요"),
	MATCH_STARTED("이사가 시작됐어요"),
	MATCH_COMPLETED("이사가 완료됐어요"),
	MOVE_REMINDER("이사 예정일이 다가왔어요");

	private final String title;

	NotificationType(String title) {
		this.title = title;
	}

	public String title() {
		return title;
	}
}
