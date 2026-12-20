package com.naisa.domain.notification.domain;

/** 알림을 눌렀을 때 여는 화면. {@code PARTNER_}는 업체 콘솔, 나머지는 요청자의 프로젝트 화면이다. */
public enum NotificationScreen {
	QUOTE_REQUEST,
	OFFER,
	MATCH,
	PARTNER_REQUEST,
	PARTNER_OFFER,
	PARTNER_MATCH
}
