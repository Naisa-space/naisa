package com.naisa.domain.partner.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.partner.service.PartnerProfile;
import com.naisa.domain.partner.service.PartnerProfileService;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 승인된 업체 회원 전용(/api/partner/**는 DB 역할이 PARTNER인 회원만 들어온다). */
@RestController
@RequestMapping("/api/partner/me")
@RequiredArgsConstructor
public class PartnerProfileController {

	private final PartnerProfileService profileService;

	@GetMapping
	public ApiResponse<PartnerProfile> getMine(@AuthenticationPrincipal NaisaOAuth2User principal) {
		return ApiResponse.ok(profileService.getMine(principal.userId()));
	}

	/** 사업자등록번호·승인·이용 상태는 받지 않는다. */
	@PutMapping("/profile")
	public ApiResponse<PartnerProfile> updateProfile(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody ProfileRequest request) {
		return ApiResponse.ok(profileService.updateProfile(principal.userId(), new PartnerProfileService.ProfileInput(
			request.name(), request.representativeName(), request.phone(), request.businessAddress(),
			request.introduction())));
	}

	public record ProfileRequest(
		@NotBlank @Size(max = 100) String name,
		@NotBlank @Size(max = 50) String representativeName,
		@NotBlank @Size(max = 20) String phone,
		@NotBlank @Size(max = 255) String businessAddress,
		@Size(max = 1000) String introduction) {
	}
}
