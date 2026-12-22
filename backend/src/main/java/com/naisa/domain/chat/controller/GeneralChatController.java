package com.naisa.domain.chat.controller;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.naisa.domain.chat.service.GeneralChatService;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 프로젝트 없이 묻는 일반 상담. 대화를 저장하지 않는다. */
@RestController
@RequestMapping("/api/ai/general")
@RequiredArgsConstructor
public class GeneralChatController {
	private final GeneralChatService generalChatService;

	@PostMapping(value = "/messages:stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
	public SseEmitter stream(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody GeneralRequest request) {
		return generalChatService.start(principal.userId(), request.content(), request.history());
	}

	public record GeneralRequest(@NotBlank String content,
		@Size(max = 40) List<GeneralChatService.Turn> history) { }
}
