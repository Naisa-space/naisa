package com.naisa.domain.notification.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter.SseEventBuilder;

import com.naisa.global.security.JwtProperties;

/**
 * 접속 중인 회원에게 새 알림을 보낸다(SSE). 저장된 알림이 기준이고 이 전송은 빠른 안내일 뿐이라,
 * 놓친 알림은 화면이 다시 연결하면서 목록으로 받는다.
 * 연결은 이 서버의 메모리에 있다. 서버를 여러 대로 늘리면 다른 서버의 수신자에게 전할 브로커가 필요하다.
 */
@Service
public class NotificationStreamService {

	static final int MAX_CONNECTIONS = 10;
	/** 토큰이 유효한 시간만큼만 열어 둔다. 로그아웃한 화면이 계속 받지 않게 끊고, 화면은 새 토큰으로 다시 연결한다. */
	private static final long TIMEOUT_MS = JwtProperties.ACCESS_TOKEN_TTL.toMillis();
	private static final long HEARTBEAT_MS = 25_000;

	/** 회원별 연결(먼저 연결한 순). 목록은 바꾸지 않고 새로 만들어 넣으므로 보내는 쪽이 잠금 없이 읽는다. */
	private final Map<Long, List<SseEmitter>> connections = new ConcurrentHashMap<>();

	/** 등록을 마친 뒤 ready를 보낸다. 화면은 ready를 받고 목록을 다시 읽어 연결 전후의 빈틈을 메운다. */
	public SseEmitter connect(Long userId) {
		SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
		emitter.onCompletion(() -> remove(userId, emitter));
		emitter.onTimeout(emitter::complete);
		emitter.onError(ignored -> remove(userId, emitter));
		SseEmitter[] oldest = new SseEmitter[1];
		connections.compute(userId, (id, current) -> {
			List<SseEmitter> emitters = current == null ? new ArrayList<>() : new ArrayList<>(current);
			if (emitters.size() >= MAX_CONNECTIONS) oldest[0] = emitters.removeFirst();
			emitters.add(emitter);
			return List.copyOf(emitters);
		});
		if (oldest[0] != null) oldest[0].complete();
		send(userId, emitter, SseEmitter.event().name("ready").data("{}", MediaType.APPLICATION_JSON));
		return emitter;
	}

	/** 저장이 커밋된 뒤에만 보낸다. 느린 연결이 업무 요청을 붙잡지 않도록 연결마다 따로 보낸다. */
	@TransactionalEventListener(fallbackExecution = true)
	void onCreated(NotificationCreated event) {
		for (SseEmitter emitter : connections.getOrDefault(event.recipientId(), List.of())) {
			Thread.startVirtualThread(() -> send(event.recipientId(), emitter, SseEmitter.event().name("notification")
				.id(event.notification().id().toString()).data(event.notification(), MediaType.APPLICATION_JSON)));
		}
	}

	/** 중간 프록시가 조용한 연결을 끊지 않게 하고, 이미 끊긴 연결을 정리한다. */
	@Scheduled(fixedDelay = HEARTBEAT_MS, initialDelay = HEARTBEAT_MS)
	void heartbeat() {
		connections.forEach((userId, emitters) -> emitters.forEach(emitter ->
			Thread.startVirtualThread(() -> send(userId, emitter, SseEmitter.event().comment("ping")))));
	}

	private void send(Long userId, SseEmitter emitter, SseEventBuilder event) {
		try {
			emitter.send(event);
		}
		catch (IOException | IllegalStateException exception) {
			remove(userId, emitter);
		}
	}

	private void remove(Long userId, SseEmitter emitter) {
		connections.computeIfPresent(userId, (id, emitters) -> {
			List<SseEmitter> left = emitters.stream().filter(item -> item != emitter).toList();
			return left.isEmpty() ? null : left;
		});
	}
}
