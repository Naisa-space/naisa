package com.naisa.domain.chat.service;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.naisa.domain.chat.domain.ChatMessage;
import com.naisa.domain.chat.integration.AiModelClient;
import com.naisa.domain.chat.integration.AiProperties;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatStreamService {
	private final ChatConversationService conversationService;
	private final AiModelClient modelClient;
	private final AiProperties properties;
	private final AiRequestRateLimiter rateLimiter;

	public SseEmitter start(Long projectId, Long conversationId, Long userId, java.util.UUID requestId, String content) {
		String question = validate(content);
		conversationService.requireOwned(projectId, conversationId, userId);
		if (!properties.enabled()) throw new BusinessException(ErrorCode.AI_NOT_READY);
		rateLimiter.acquire(userId);
		String requestKey = requestId == null ? java.util.UUID.randomUUID().toString() : requestId.toString();
		ChatConversationService.RequestStart request = conversationService
			.beginRequest(projectId, conversationId, userId, requestKey, question);

		SseEmitter emitter = new SseEmitter(properties.getAgentTimeout().plus(properties.getStreamGrace()).toMillis());
		AtomicReference<TerminalState> state = new AtomicReference<>(TerminalState.OPEN);
		AtomicReference<Thread> worker = new AtomicReference<>();
		AtomicReference<Thread> watchdog = new AtomicReference<>();
		Runnable disconnect = () -> {
			if (!state.compareAndSet(TerminalState.OPEN, TerminalState.DISCONNECTED)) return;
			conversationService.failRequest(request.question());
			Thread thread = worker.get();
			if (thread != null && thread != Thread.currentThread()) thread.interrupt();
			interrupt(watchdog.get());
		};
		emitter.onCompletion(disconnect);
		emitter.onError(ignored -> disconnect.run());
		Runnable timeout = () -> {
			if (!state.compareAndSet(TerminalState.OPEN, TerminalState.TIMEOUT)) return;
			conversationService.failRequest(request.question());
			emitError(emitter, ErrorCode.AI_TIMEOUT);
			Thread thread = worker.get();
			if (thread != null && thread != Thread.currentThread()) thread.interrupt();
		};
		emitter.onTimeout(timeout);

		Thread thread = Thread.ofVirtual().name("naisa-ai-" + conversationId).unstarted(() -> {
			boolean answerSaved = false;
			try {
				if (request.completedAnswer() != null) {
					if (!state.compareAndSet(TerminalState.OPEN, TerminalState.WORKER)) return;
					sendDone(emitter, conversationId, request.completedAnswer());
					state.set(TerminalState.CLOSED);
					emitter.complete();
					interrupt(watchdog.get());
					return;
				}
				AiModelClient.Answer answer = modelClient.generate(
					new AiModelClient.Request(projectId, userId,
						conversationService.getRecentHistory(projectId, conversationId, userId,
							request.question().getId())),
					delta -> sendDelta(emitter, state, conversationId, delta),
					event -> sendEvent(emitter, state, event));
				if (!state.compareAndSet(TerminalState.OPEN, TerminalState.WORKER)) return;
				ChatMessage saved = conversationService.completeRequest(projectId, conversationId, userId,
					request.question(),
					answer.content(), answer.inputTokens(), answer.outputTokens());
				answerSaved = true;
				sendDone(emitter, conversationId, saved);
				state.set(TerminalState.CLOSED);
				emitter.complete();
				interrupt(watchdog.get());
			}
			catch (ClientDisconnectedException exception) {
				state.set(TerminalState.DISCONNECTED);
				if (!answerSaved) conversationService.failRequest(request.question());
			}
			catch (Exception exception) {
				if (!state.compareAndSet(TerminalState.OPEN, TerminalState.WORKER)
					&& state.get() != TerminalState.WORKER) return;
				if (!answerSaved) conversationService.failRequest(request.question());
				ErrorCode code = exception instanceof BusinessException business
					? business.getErrorCode() : ErrorCode.AI_PROVIDER_ERROR;
				emitError(emitter, code,
					exception instanceof BusinessException ? exception.getMessage() : code.getMessage());
				state.set(TerminalState.CLOSED);
				interrupt(watchdog.get());
			}
		});
		worker.set(thread);
		thread.start();
		Thread deadline = Thread.ofVirtual().name("naisa-ai-timeout-" + conversationId).unstarted(() -> {
			try {
				Thread.sleep(properties.getAgentTimeout());
				timeout.run();
			}
			catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
		});
		watchdog.set(deadline);
		deadline.start();
		return emitter;
	}

	private static void interrupt(Thread thread) {
		if (thread != null && thread != Thread.currentThread()) thread.interrupt();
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

	private static void sendDelta(SseEmitter emitter, AtomicReference<TerminalState> state,
		Long conversationId, String delta) {
		if (state.get() != TerminalState.OPEN) throw new ClientDisconnectedException();
		try {
			send(emitter, SseEmitter.event().name("message").data(Map.of(
				"conversationId", conversationId, "delta", delta)));
		}
		catch (ClientDisconnectedException exception) {
			state.set(TerminalState.DISCONNECTED);
			throw exception;
		}
	}

	/** Tool이 화면에 보낸 것. 답변이 끝나기 전에 도착하며, 연결이 이미 닫혔으면 버린다. */
	private static void sendEvent(SseEmitter emitter, AtomicReference<TerminalState> state,
		AiModelClient.Event event) {
		if (state.get() != TerminalState.OPEN || event.name() == null || event.data() == null) return;
		send(emitter, SseEmitter.event().name(event.name()).data(event.data()));
	}

	private static void sendDone(SseEmitter emitter, Long conversationId, ChatMessage saved) {
		send(emitter, SseEmitter.event().name("done").data(Map.of(
			"conversationId", conversationId,
			"messageId", saved.getId(),
			"requestId", saved.getRequestId(),
			"inputTokens", saved.getInputTokens(),
			"outputTokens", saved.getOutputTokens())));
	}

	private static void emitError(SseEmitter emitter, ErrorCode code) { emitError(emitter, code, code.getMessage()); }
	private static void emitError(SseEmitter emitter, ErrorCode code, String message) {
		try {
			send(emitter, SseEmitter.event().name("error").data(Map.of(
				"code", code.getCode(), "message", message)));
			emitter.complete();
		}
		catch (ClientDisconnectedException ignored) { }
	}

	private static void send(SseEmitter emitter, SseEmitter.SseEventBuilder event) {
		try { emitter.send(event); }
		catch (IOException | IllegalStateException exception) { throw new ClientDisconnectedException(); }
	}

	private static final class ClientDisconnectedException extends RuntimeException { }
	private enum TerminalState { OPEN, WORKER, TIMEOUT, DISCONNECTED, CLOSED }
}
