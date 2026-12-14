package com.naisa.domain.chat.service;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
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

	public SseEmitter start(Long projectId, Long conversationId, Long userId, String content) {
		String question = validate(content);
		conversationService.requireOwned(projectId, conversationId, userId);
		rateLimiter.acquire(userId);
		conversationService.saveUserMessage(projectId, conversationId, userId, question);

		SseEmitter emitter = new SseEmitter(properties.getResponseTimeout().plusSeconds(10).toMillis());
		AtomicBoolean closed = new AtomicBoolean();
		AtomicReference<Thread> worker = new AtomicReference<>();
		Runnable cancel = () -> {
			closed.set(true);
			Thread thread = worker.get();
			if (thread != null && thread != Thread.currentThread()) thread.interrupt();
		};
		emitter.onCompletion(cancel);
		emitter.onTimeout(cancel);
		emitter.onError(ignored -> cancel.run());

		Thread thread = Thread.ofVirtual().name("naisa-ai-" + conversationId).unstarted(() -> {
			try {
				AiModelClient.Answer answer = modelClient.generate(
					new AiModelClient.Request(projectId, userId,
						conversationService.getRecentHistory(projectId, conversationId, userId)),
					delta -> sendDelta(emitter, closed, conversationId, delta));
				if (closed.get()) return;
				ChatMessage saved = conversationService.saveAssistantMessage(projectId, conversationId, userId,
					answer.content(), answer.inputTokens(), answer.outputTokens());
				send(emitter, SseEmitter.event().name("done").data(Map.of(
					"conversationId", conversationId,
					"messageId", saved.getId(),
					"inputTokens", answer.inputTokens(),
					"outputTokens", answer.outputTokens())));
				emitter.complete();
			}
			catch (ClientDisconnectedException exception) {
				closed.set(true);
			}
			catch (Exception exception) {
				if (closed.get()) return;
				ErrorCode code = exception instanceof BusinessException business
					? business.getErrorCode() : ErrorCode.AI_PROVIDER_ERROR;
				String message = exception instanceof BusinessException ? exception.getMessage() : code.getMessage();
				try {
					send(emitter, SseEmitter.event().name("error").data(Map.of(
						"code", code.getCode(), "message", message)));
					emitter.complete();
				}
				catch (ClientDisconnectedException ignored) { closed.set(true); }
			}
		});
		worker.set(thread);
		thread.start();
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

	private static void sendDelta(SseEmitter emitter, AtomicBoolean closed, Long conversationId, String delta) {
		if (closed.get()) throw new ClientDisconnectedException();
		try {
			send(emitter, SseEmitter.event().name("message").data(Map.of(
				"conversationId", conversationId, "delta", delta)));
		}
		catch (ClientDisconnectedException exception) {
			closed.set(true);
			throw exception;
		}
	}

	private static void send(SseEmitter emitter, SseEmitter.SseEventBuilder event) {
		try { emitter.send(event); }
		catch (IOException | IllegalStateException exception) { throw new ClientDisconnectedException(); }
	}

	private static final class ClientDisconnectedException extends RuntimeException { }
}
