package com.naisa.domain.notification.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.notification.domain.NotificationTarget;
import com.naisa.domain.notification.domain.NotificationType;
import com.naisa.domain.notification.domain.ServiceNotification;
import com.naisa.domain.notification.repository.ServiceNotificationRepository;
import com.naisa.domain.notification.repository.ServiceNotificationRepository.NewNotification;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/** 서비스 알림의 저장과 본인 알림 조회 */
@Service
@RequiredArgsConstructor
public class NotificationService {

	private final ServiceNotificationRepository repository;
	private final ApplicationEventPublisher events;

	/**
	 * 수신자 한 명에게 알림을 저장한다. 부르는 쪽 트랜잭션에 참여해 업무 변경이 되돌려지면 알림도 남지 않는다.
	 * 같은 사건(eventKey)·종류·수신자는 몇 번을 불러도 한 번만 저장한다. 스케줄러가 같은 사건을 되풀이해 찾으므로
	 * 먼저 조회해 헛된 INSERT를 줄이고, 겹친 실행은 DB의 UK가 막는다.
	 */
	@Transactional
	public void send(Long recipientId, NotificationType type, String eventKey, NotificationTarget target, String body) {
		if (repository.exists(recipientId, type, eventKey)) return;
		NewNotification row = new NewNotification();
		row.recipientId = recipientId;
		row.type = type;
		row.eventKey = eventKey;
		row.target = target;
		row.body = body;
		row.now = now();
		if (repository.insert(row) == 1) {
			events.publishEvent(new NotificationCreated(recipientId, NotificationView.of(new ServiceNotification(row.id, type,
				body, target.screen(), target.projectId(), target.requestId(), target.offerId(), target.matchId(), row.now,
				null))));
		}
	}

	/** 본인 알림(최근 순). 새 알림이 와도 밀리지 않도록 쪽 번호 대신 마지막 ID로 이어 본다. */
	@Transactional(readOnly = true)
	public NotificationSlice list(Long userId, boolean unreadOnly, Long before, int size) {
		List<ServiceNotification> found = repository.findAll(userId, unreadOnly, before, size + 1);
		List<NotificationView> content = found.stream().limit(size).map(NotificationView::of).toList();
		return new NotificationSlice(content, found.size() > size ? content.getLast().id() : null);
	}

	@Transactional(readOnly = true)
	public UnreadCount unreadCount(Long userId) {
		return new UnreadCount(repository.countUnread(userId));
	}

	/** 읽음으로 바꾸고 남은 미확인 개수를 돌려준다. */
	@Transactional
	public UnreadCount read(Long userId, Long notificationId) {
		if (repository.read(userId, notificationId, now()) == 0 && !repository.existsOf(userId, notificationId)) {
			throw new BusinessException(ErrorCode.NOTIFICATION_NOT_FOUND);
		}
		return unreadCount(userId);
	}

	@Transactional
	public UnreadCount readUpTo(Long userId, Long upToId) {
		repository.readUpTo(userId, upToId, now());
		return unreadCount(userId);
	}

	/** nextBefore가 null이면 마지막이다. */
	public record NotificationSlice(List<NotificationView> content, Long nextBefore) {
	}

	public record UnreadCount(long count) {
	}

	private static LocalDateTime now() {
		return LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS);
	}
}
