package com.naisa.domain.chat.domain;

import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatMessage {
	private Long id;
	private Long conversationId;
	private ChatRole role;
	private ChatMessageStatus status;
	private String requestId;
	private Long replyToMessageId;
	private String content;
	private Integer inputTokens;
	private Integer outputTokens;
	private LocalDateTime createdAt;

	public ChatMessage(Long conversationId, ChatRole role, ChatMessageStatus status, String requestId,
		Long replyToMessageId, String content, Integer inputTokens, Integer outputTokens, LocalDateTime createdAt) {
		this.conversationId = conversationId;
		this.role = role;
		this.status = status;
		this.requestId = requestId;
		this.replyToMessageId = replyToMessageId;
		this.content = content;
		this.inputTokens = inputTokens;
		this.outputTokens = outputTokens;
		this.createdAt = createdAt;
	}
}
