package com.naisa.domain.notification.domain;

/** 이동할 화면과 그 화면을 여는 데 필요한 ID. 볼 수 있는지는 이동한 화면의 API가 다시 확인한다. */
public record NotificationTarget(NotificationScreen screen, Long projectId, Long requestId, Long offerId, Long matchId) {

	public static NotificationTarget request(Long projectId, Long requestId) {
		return new NotificationTarget(NotificationScreen.QUOTE_REQUEST, projectId, requestId, null, null);
	}

	public static NotificationTarget offer(Long projectId, Long requestId, Long offerId) {
		return new NotificationTarget(NotificationScreen.OFFER, projectId, requestId, offerId, null);
	}

	public static NotificationTarget match(Long projectId, Long matchId) {
		return new NotificationTarget(NotificationScreen.MATCH, projectId, null, null, matchId);
	}

	/* 업체는 요청자의 프로젝트에 들어갈 수 없으므로 프로젝트 ID를 담지 않는다. */

	public static NotificationTarget partnerRequest(Long requestId) {
		return new NotificationTarget(NotificationScreen.PARTNER_REQUEST, null, requestId, null, null);
	}

	public static NotificationTarget partnerOffer(Long offerId) {
		return new NotificationTarget(NotificationScreen.PARTNER_OFFER, null, null, offerId, null);
	}

	public static NotificationTarget partnerMatch(Long matchId) {
		return new NotificationTarget(NotificationScreen.PARTNER_MATCH, null, null, null, matchId);
	}
}
