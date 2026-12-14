package com.naisa.domain.chat.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.chat.domain.ChatConversation;
import com.naisa.domain.chat.domain.ChatMessage;
import com.naisa.domain.chat.domain.ChatMessageStatus;
import com.naisa.domain.chat.domain.ChatRole;
import com.naisa.domain.chat.service.ChatConversationService;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/projects/{projectId}/ai/conversations")
@RequiredArgsConstructor
@Validated
public class ChatConversationController {
	private final ChatConversationService conversationService;

	@PostMapping
	public ResponseEntity<ApiResponse<ConversationResponse>> create(
		@AuthenticationPrincipal NaisaOAuth2User principal, @PathVariable @Positive Long projectId) {
		ConversationResponse response = ConversationResponse.from(conversationService.create(projectId, principal.userId()));
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
	}

	@GetMapping
	public ApiResponse<ConversationPageResponse> getConversations(
		@AuthenticationPrincipal NaisaOAuth2User principal, @PathVariable @Positive Long projectId,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
		ChatConversationService.ConversationPage result = conversationService
			.getConversations(projectId, principal.userId(), page, size);
		return ApiResponse.ok(ConversationPageResponse.from(result));
	}

	@GetMapping("/{conversationId}/messages")
	public ApiResponse<MessagePageResponse> getMessages(
		@AuthenticationPrincipal NaisaOAuth2User principal, @PathVariable @Positive Long projectId,
		@PathVariable @Positive Long conversationId,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "50") @Min(1) @Max(100) int size) {
		ChatConversationService.MessagePage result = conversationService
			.getMessages(projectId, conversationId, principal.userId(), page, size);
		return ApiResponse.ok(MessagePageResponse.from(result));
	}

	public record ConversationResponse(Long id, Long projectId, String title, LocalDateTime createdAt,
		LocalDateTime updatedAt) {
		static ConversationResponse from(ChatConversation conversation) {
			return new ConversationResponse(conversation.getId(), conversation.getProjectId(), conversation.getTitle(),
				conversation.getCreatedAt(), conversation.getUpdatedAt());
		}
	}

	public record MessageResponse(Long id, ChatRole role, ChatMessageStatus status, String requestId,
		Long replyToMessageId, String content,
		Integer inputTokens, Integer outputTokens, LocalDateTime createdAt) {
		static MessageResponse from(ChatMessage message) {
			return new MessageResponse(message.getId(), message.getRole(), message.getStatus(), message.getRequestId(),
				message.getReplyToMessageId(), message.getContent(),
				message.getInputTokens(), message.getOutputTokens(), message.getCreatedAt());
		}
	}

	public record ConversationPageResponse(List<ConversationResponse> content, int page, int size,
		long totalElements, long totalPages) {
		static ConversationPageResponse from(ChatConversationService.ConversationPage page) {
			return new ConversationPageResponse(page.content().stream().map(ConversationResponse::from).toList(),
				page.page(), page.size(), page.totalElements(), page.totalPages());
		}
	}

	public record MessagePageResponse(List<MessageResponse> content, int page, int size,
		long totalElements, long totalPages) {
		static MessagePageResponse from(ChatConversationService.MessagePage page) {
			return new MessagePageResponse(page.content().stream().map(MessageResponse::from).toList(),
				page.page(), page.size(), page.totalElements(), page.totalPages());
		}
	}
}
