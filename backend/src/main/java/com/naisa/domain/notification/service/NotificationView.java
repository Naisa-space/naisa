package com.naisa.domain.notification.service;

import java.time.LocalDateTime;

import com.naisa.domain.notification.domain.NotificationTarget;
import com.naisa.domain.notification.domain.NotificationType;
import com.naisa.domain.notification.domain.ServiceNotification;

/** 알림 한 건의 응답. 목록과 실시간 전송이 같은 형식을 쓴다. */
public record NotificationView(Long id, NotificationType type, String title, String body, NotificationTarget target,
	boolean read, LocalDateTime createdAt) {

	static NotificationView of(ServiceNotification notification) {
		return new NotificationView(notification.id(), notification.type(), notification.type().title(), notification.body(),
			new NotificationTarget(notification.screen(), notification.projectId(), notification.requestId(),
				notification.offerId(), notification.matchId()),
			notification.readAt() != null, notification.createdAt());
	}
}
