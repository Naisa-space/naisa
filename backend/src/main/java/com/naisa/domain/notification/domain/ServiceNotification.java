package com.naisa.domain.notification.domain;

import java.time.LocalDateTime;

/** 수신자 한 명에게 저장한 알림. 시각은 UTC다. */
public record ServiceNotification(Long id, NotificationType type, String body, NotificationScreen screen, Long projectId,
	Long requestId, Long offerId, Long matchId, LocalDateTime createdAt, LocalDateTime readAt) {
}
