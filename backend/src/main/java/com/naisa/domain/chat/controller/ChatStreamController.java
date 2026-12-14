package com.naisa.domain.chat.controller;

import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.util.UUID;

import com.naisa.domain.chat.service.ChatStreamService;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/projects/{projectId}/ai/conversations")
@RequiredArgsConstructor
public class ChatStreamController {
	private final ChatStreamService streamService;

	@PostMapping(value = "/{conversationId}/messages:stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
	public SseEmitter stream(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long conversationId,
		@Valid @RequestBody StreamRequest request) {
		return streamService.start(projectId, conversationId, principal.userId(), request.requestId(), request.content());
	}

	public record StreamRequest(@NotNull UUID requestId, @NotBlank String content) { }
}
