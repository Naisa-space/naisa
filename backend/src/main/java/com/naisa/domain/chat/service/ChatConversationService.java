package com.naisa.domain.chat.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.chat.domain.ChatConversation;
import com.naisa.domain.chat.domain.ChatMessage;
import com.naisa.domain.chat.domain.ChatMessageStatus;
import com.naisa.domain.chat.domain.ChatRole;
import com.naisa.domain.chat.repository.ChatConversationRepository;
import com.naisa.domain.chat.repository.ChatMessageRepository;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatConversationService {
	private static final String DEFAULT_TITLE = "새 대화";
	private static final int HISTORY_LIMIT = 30;
	private static final Duration STALE_REQUEST_AFTER = Duration.ofMinutes(2);

	private final ProjectService projectService;
	private final ChatConversationRepository conversationRepository;
	private final ChatMessageRepository messageRepository;

	@Transactional
	public ChatConversation create(Long projectId, Long userId) {
		projectService.getProject(projectId, userId);
		ChatConversation conversation = new ChatConversation(projectId, userId, DEFAULT_TITLE, now());
		conversationRepository.insert(conversation);
		return conversation;
	}

	@Transactional(readOnly = true)
	public ConversationPage getConversations(Long projectId, Long userId, int page, int size) {
		projectService.getProject(projectId, userId);
		long total = conversationRepository.countOwned(projectId, userId);
		long offset = (long) page * size;
		List<ChatConversation> content = offset >= total ? List.of()
			: conversationRepository.findOwnedPage(projectId, userId, size, offset);
		return new ConversationPage(content, page, size, total, pages(total, size));
	}

	@Transactional(readOnly = true)
	public MessagePage getMessages(Long projectId, Long conversationId, Long userId, int page, int size) {
		ChatConversation conversation = requireOwned(projectId, conversationId, userId);
		long total = messageRepository.count(conversation.getId());
		long offset = (long) page * size;
		List<ChatMessage> content = offset >= total ? List.of()
			: messageRepository.findPage(conversationId, size, offset);
		return new MessagePage(content, page, size, total, pages(total, size));
	}

	@Transactional(readOnly = true)
	public List<ChatMessage> getRecentHistory(Long projectId, Long conversationId, Long userId, Long throughMessageId) {
		ChatConversation conversation = requireOwned(projectId, conversationId, userId);
		return messageRepository.findRecentThrough(conversation.getId(), throughMessageId, HISTORY_LIMIT);
	}

	@Transactional
	public RequestStart beginRequest(Long projectId, Long conversationId, Long userId, String requestId,
		String content) {
		projectService.getProject(projectId, userId);
		ChatConversation conversation = conversationRepository.lockOwned(conversationId, projectId, userId)
			.orElseThrow(() -> new BusinessException(ErrorCode.AI_CONVERSATION_FORBIDDEN));
		messageRepository.failStaleProcessing(conversationId, now().minus(STALE_REQUEST_AFTER));
		ChatMessage existing = messageRepository.findByRequest(conversationId, requestId, "USER").orElse(null);
		if (existing != null) {
			if (existing.getStatus() == ChatMessageStatus.PROCESSING) {
				throw new BusinessException(ErrorCode.AI_REQUEST_IN_PROGRESS);
			}
			if (existing.getStatus() == ChatMessageStatus.COMPLETED) {
				ChatMessage answer = messageRepository.findByRequest(conversationId, requestId, "ASSISTANT")
					.orElseThrow(() -> new BusinessException(ErrorCode.INTERNAL_ERROR));
				return new RequestStart(existing, answer);
			}
			if (messageRepository.countProcessing(conversationId) > 0
				|| messageRepository.changeStatus(existing.getId(), "FAILED", "PROCESSING") != 1) {
				throw new BusinessException(ErrorCode.AI_REQUEST_IN_PROGRESS);
			}
			return new RequestStart(existing, null);
		}
		if (messageRepository.countProcessing(conversationId) > 0) {
			throw new BusinessException(ErrorCode.AI_REQUEST_IN_PROGRESS);
		}
		LocalDateTime now = now();
		ChatMessage message = new ChatMessage(conversation.getId(), ChatRole.USER, ChatMessageStatus.PROCESSING,
			requestId, null, content, null, null, now);
		messageRepository.insert(message);
		conversationRepository.touch(conversationId, projectId, userId, title(content), now);
		return new RequestStart(message, null);
	}

	@Transactional
	public ChatMessage completeRequest(Long projectId, Long conversationId, Long userId, ChatMessage question,
		String content, int inputTokens, int outputTokens) {
		ChatConversation conversation = requireOwned(projectId, conversationId, userId);
		LocalDateTime now = now();
		ChatMessage message = new ChatMessage(conversation.getId(), ChatRole.ASSISTANT, ChatMessageStatus.COMPLETED,
			question.getRequestId(), question.getId(), content, inputTokens, outputTokens, now);
		messageRepository.insert(message);
		if (messageRepository.changeStatus(question.getId(), "PROCESSING", "COMPLETED") != 1) {
			throw new BusinessException(ErrorCode.AI_REQUEST_IN_PROGRESS);
		}
		conversationRepository.touch(conversationId, projectId, userId, DEFAULT_TITLE, now);
		return message;
	}

	@Transactional
	public void failRequest(ChatMessage question) {
		messageRepository.changeStatus(question.getId(), "PROCESSING", "FAILED");
	}

	@Transactional(readOnly = true)
	public ChatConversation requireOwned(Long projectId, Long conversationId, Long userId) {
		projectService.getProject(projectId, userId);
		return conversationRepository.findOwned(conversationId, projectId, userId)
			.orElseThrow(() -> new BusinessException(ErrorCode.AI_CONVERSATION_FORBIDDEN));
	}

	private static long pages(long total, int size) {
		return total == 0 ? 0 : (total + size - 1) / size;
	}

	private static String title(String content) {
		String compact = content.strip().replaceAll("\\s+", " ");
		return compact.codePointCount(0, compact.length()) <= 40 ? compact
			: compact.substring(0, compact.offsetByCodePoints(0, 40)) + "…";
	}

	private static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }

	public record ConversationPage(List<ChatConversation> content, int page, int size, long totalElements,
		long totalPages) { }
	public record MessagePage(List<ChatMessage> content, int page, int size, long totalElements,
		long totalPages) { }
	public record RequestStart(ChatMessage question, ChatMessage completedAnswer) { }
}
