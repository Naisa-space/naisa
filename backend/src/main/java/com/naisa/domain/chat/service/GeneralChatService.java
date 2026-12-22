package com.naisa.domain.chat.service;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.naisa.domain.chat.domain.ChatMessage;
import com.naisa.domain.chat.domain.ChatMessageStatus;
import com.naisa.domain.chat.domain.ChatRole;
import com.naisa.domain.chat.integration.AiModelClient;
import com.naisa.domain.chat.integration.AiProperties;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 프로젝트 없이 묻는 일반 상담. 대화를 서버에 저장하지 않고, 화면이 보낸 최근 대화만 모델에 넘긴다.
 * 프로젝트 데이터를 읽는 Tool은 쓰지 않고 지식 문서 검색(search_knowledge)만 쓴다.
 */
@Service
@RequiredArgsConstructor
public class GeneralChatService {
	/** 함께 받는 이전 대화 수. 입력 토큰 한도(8,000) 안에 들게 한다. */
	public static final int MAX_HISTORY = 10;
	/** 이전 답변 하나의 최대 길이. 화면이 보낸 값이라 길이를 제한한다. */
	public static final int MAX_HISTORY_CHARS = 4_000;

	private final AiModelClient modelClient;
	private final AiProperties properties;
	private final AiRequestRateLimiter rateLimiter;

	public record Turn(ChatRole role, String content) { }

	public SseEmitter start(Long userId, String content, List<Turn> history) {
		String question = validate(content);
		List<ChatMessage> messages = toMessages(history, question);
		if (!properties.enabled()) throw new BusinessException(ErrorCode.AI_NOT_READY);
		rateLimiter.acquire(userId);

		SseEmitter emitter = new SseEmitter(properties.getAgentTimeout().plus(properties.getStreamGrace()).toMillis());
		AtomicBoolean open = new AtomicBoolean(true);
		AtomicReference<Thread> worker = new AtomicReference<>();
		Runnable stop = () -> {
			Thread thread = worker.get();
			if (thread != null && thread != Thread.currentThread()) thread.interrupt();
		};
		emitter.onCompletion(() -> { if (open.getAndSet(false)) stop.run(); });
		emitter.onError(ignored -> { if (open.getAndSet(false)) stop.run(); });
		emitter.onTimeout(() -> {
			if (!open.getAndSet(false)) return;
			emitError(emitter, ErrorCode.AI_TIMEOUT, ErrorCode.AI_TIMEOUT.getMessage());
			stop.run();
		});

		worker.set(Thread.ofVirtual().name("naisa-ai-general-" + userId).unstarted(() -> {
			try {
				AiModelClient.Answer answer = modelClient.generate(new AiModelClient.Request(null, userId, messages),
					delta -> send(emitter, open, "message", Map.of("delta", delta)),
					event -> {
						if (event.name() != null && event.data() != null) send(emitter, open, event.name(), event.data());
					});
				send(emitter, open, "done", Map.of("inputTokens", answer.inputTokens(), "outputTokens", answer.outputTokens()));
				if (open.getAndSet(false)) emitter.complete();
			}
			catch (Disconnected ignored) {
				open.set(false);
			}
			catch (Exception exception) {
				if (!open.getAndSet(false)) return;
				ErrorCode code = exception instanceof BusinessException business
					? business.getErrorCode() : ErrorCode.AI_PROVIDER_ERROR;
				emitError(emitter, code, exception instanceof BusinessException ? exception.getMessage() : code.getMessage());
			}
		}));
		worker.get().start();
		return emitter;
	}

	private String validate(String content) {
		if (content == null || content.isBlank()) throw new BusinessException(ErrorCode.AI_INVALID_REQUEST);
		String value = content.strip();
		if (value.codePointCount(0, value.length()) > properties.getMaxInputChars()) {
			throw new BusinessException(ErrorCode.AI_INVALID_REQUEST,
				"질문은 " + properties.getMaxInputChars() + "자 이하여야 합니다.");
		}
		return value;
	}

	/** 화면이 보낸 이전 대화는 최근 것만, 길이를 제한해 쓴다. 역할은 사용자·답변만 받는다. */
	private static List<ChatMessage> toMessages(List<Turn> history, String question) {
		List<Turn> turns = history == null ? List.of() : history;
		if (turns.size() > MAX_HISTORY) turns = turns.subList(turns.size() - MAX_HISTORY, turns.size());
		List<ChatMessage> messages = new ArrayList<>();
		LocalDateTime now = LocalDateTime.now();
		for (Turn turn : turns) {
			if (turn == null || turn.role() == null || turn.content() == null || turn.content().isBlank()) continue;
			if (turn.role() != ChatRole.USER && turn.role() != ChatRole.ASSISTANT) continue;
			String text = turn.content().length() > MAX_HISTORY_CHARS
				? turn.content().substring(0, MAX_HISTORY_CHARS) : turn.content();
			messages.add(new ChatMessage(null, turn.role(), ChatMessageStatus.COMPLETED, null, null, text, null, null, now));
		}
		messages.add(new ChatMessage(null, ChatRole.USER, ChatMessageStatus.COMPLETED, null, null, question, null, null, now));
		return messages;
	}

	private static void send(SseEmitter emitter, AtomicBoolean open, String name, Object data) {
		if (!open.get()) throw new Disconnected();
		try { emitter.send(SseEmitter.event().name(name).data(data)); }
		catch (IOException | IllegalStateException exception) { throw new Disconnected(); }
	}

	private static void emitError(SseEmitter emitter, ErrorCode code, String message) {
		try {
			emitter.send(SseEmitter.event().name("error").data(Map.of("code", code.getCode(), "message", message)));
			emitter.complete();
		}
		catch (IOException | IllegalStateException ignored) { }
	}

	private static final class Disconnected extends RuntimeException { }
}
