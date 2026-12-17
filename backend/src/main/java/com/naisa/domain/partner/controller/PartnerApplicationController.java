package com.naisa.domain.partner.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.partner.service.PartnerApplicationService;
import com.naisa.domain.partner.service.PartnerApplicationView;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 로그인한 회원 본인의 업체 가입 신청. 경로에 업체 ID를 받지 않아 다른 회원의 신청에 닿지 않는다. */
@RestController
@RequestMapping("/api/partner-applications/me")
@RequiredArgsConstructor
public class PartnerApplicationController {

	private final PartnerApplicationService applicationService;

	/** 신청이 없으면 {@code data: null} */
	@GetMapping
	public ApiResponse<PartnerApplicationView> getMine(@AuthenticationPrincipal NaisaOAuth2User principal) {
		return ApiResponse.ok(applicationService.getMine(principal.userId()).orElse(null));
	}

	@PostMapping
	public ApiResponse<PartnerApplicationView> start(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody StartRequest request) {
		return ApiResponse.ok(applicationService.start(principal.userId(), request.companyName()));
	}

	/** 역할·승인 상태 필드는 없다. 알 수 없는 필드는 무시한다. */
	public record StartRequest(@NotBlank @Size(max = 100) String companyName) {
	}
}
