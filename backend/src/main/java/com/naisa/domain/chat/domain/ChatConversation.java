package com.naisa.domain.chat.domain;

import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatConversation {
	private Long id;
	private Long projectId;
	private Long userId;
	private String title;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;

	public ChatConversation(Long projectId, Long userId, String title, LocalDateTime now) {
		this.projectId = projectId;
		this.userId = userId;
		this.title = title;
		this.createdAt = now;
		this.updatedAt = now;
	}
}
