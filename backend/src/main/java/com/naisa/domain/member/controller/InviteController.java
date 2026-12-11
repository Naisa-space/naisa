package com.naisa.domain.member.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.member.service.InviteService;
import com.naisa.domain.member.service.InviteService.InvitePreview;
import com.naisa.domain.member.service.InviteService.JoinResult;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import lombok.RequiredArgsConstructor;

/** 초대 링크를 받은 사람이 쓴다. 로그인과 가입을 마친 사람만 부를 수 있다. */
@RestController
@RequestMapping("/api/invites/{code}")
@RequiredArgsConstructor
public class InviteController {

	private final InviteService inviteService;

	@GetMapping
	public ApiResponse<InvitePreview> preview(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable String code) {
		return ApiResponse.ok(inviteService.preview(code, principal.userId()));
	}

	@PostMapping("/join")
	public ApiResponse<JoinResult> join(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable String code, @RequestBody(required = false) JoinRequest request) {
		return ApiResponse.ok(inviteService.join(code, principal.userId(), request == null ? null : request.password()));
	}

	public record JoinRequest(String password) {
	}
}
