package com.naisa.domain.notification.service;

import java.time.LocalDate;

import com.naisa.domain.partner.domain.ServiceRegion;
import com.naisa.domain.quote.domain.MoveOutline;

/** 알림 본문에 쓰는 문구. 지역은 시·도까지만 적고 주소·연락처는 넣지 않는다. */
final class NotificationText {

	private NotificationText() {
	}

	/** 예: 서울특별시 → 경기도, 3월 1일 이사 */
	static String move(MoveOutline move) {
		return region(move.fromRegion()) + " → " + region(move.toRegion()) + ", " + date(move.moveDate()) + " 이사";
	}

	static String date(LocalDate date) {
		return date.getMonthValue() + "월 " + date.getDayOfMonth() + "일";
	}

	/** 예: 1,000,000원 */
	static String won(long amount) {
		return String.format("%,d원", amount);
	}

	private static String region(String code) {
		return ServiceRegion.valueOf(code).label();
	}
}
