package com.naisa.domain.partner.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.partner.service.PartnerProfile;
import com.naisa.domain.partner.domain.PartnerBusinessStatus;
import com.naisa.domain.partner.service.PartnerOfferingService;
import com.naisa.domain.partner.service.PartnerProfileService;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 승인된 업체 회원 전용(/api/partner/**는 DB 역할이 PARTNER인 회원만 들어온다). */
@RestController
@RequestMapping("/api/partner/me")
@RequiredArgsConstructor
public class PartnerProfileController {

	private final PartnerProfileService profileService;
	private final PartnerOfferingService offeringService;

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

	/** 서비스 가능 지역 전체 교체. 코드는 /api/partner-options의 regions */
	@PutMapping("/regions")
	public ApiResponse<PartnerProfile> updateRegions(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody RegionsRequest request) {
		return ApiResponse.ok(offeringService.updateRegions(principal.userId(), request.regions()));
	}

	/** 제공 이사 유형·부가 서비스 전체 교체. 코드는 /api/partner-options의 moveTypes·serviceOptions */
	@PutMapping("/services")
	public ApiResponse<PartnerProfile> updateServices(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody ServicesRequest request) {
		return ApiResponse.ok(offeringService.updateServices(principal.userId(), request.moveTypes(),
			request.serviceOptions()));
	}

	@PatchMapping("/business-status")
	public ApiResponse<PartnerProfile> updateBusinessStatus(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody BusinessStatusRequest request) {
		return ApiResponse.ok(profileService.updateBusinessStatus(principal.userId(), request.status()));
	}

	public record BusinessStatusRequest(@NotNull PartnerBusinessStatus status) {
	}

	public record ServicesRequest(@NotNull @Size(max = 20) List<String> moveTypes,
		@NotNull @Size(max = 20) List<String> serviceOptions) {
	}

	public record RegionsRequest(@NotNull @Size(max = 17) List<String> regions) {
	}

	public record ProfileRequest(
		@NotBlank @Size(max = 100) String name,
		@NotBlank @Size(max = 50) String representativeName,
		@NotBlank @Size(max = 20) String phone,
		@NotBlank @Size(max = 255) String businessAddress,
		@Size(max = 1000) String introduction) {
	}
}
