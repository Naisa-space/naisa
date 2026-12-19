package com.naisa.domain.partner.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.partner.domain.PartnerServiceStatus;
import com.naisa.domain.partner.service.PartnerProfile;
import com.naisa.domain.partner.service.PartnerProfileService;
import com.naisa.domain.partner.service.PartnerReviewService;
import com.naisa.domain.partner.service.PartnerReviewService.PartnerPage;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 관리자의 업체 서비스 이용 상태 관리. 가입 승인 결과와 업체 영업 상태는 바꾸지 않는다. */
@RestController
@RequestMapping("/api/admin/partners")
@RequiredArgsConstructor
@Validated
public class AdminPartnerStatusController {

	private final PartnerProfileService profileService;
	private final PartnerReviewService reviewService;

	/** 등록 업체 목록. serviceStatus를 비우면 전체 */
	@GetMapping
	public ApiResponse<PartnerPage> list(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(required = false) PartnerServiceStatus serviceStatus,
		@RequestParam(required = false) @Size(max = 100) String q,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(reviewService.listPartners(principal.userId(), serviceStatus, q, page, size));
	}

	/** 정지(SUSPENDED, 사유 필수)·해제(ACTIVE). 같은 상태 요청은 바꾸지 않는다. */
	@PatchMapping("/{companyId}/service-status")
	public ApiResponse<PartnerProfile> updateServiceStatus(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long companyId, @Valid @RequestBody ServiceStatusRequest request) {
		return ApiResponse.ok(profileService.updateServiceStatus(companyId, principal.userId(), request.status(),
			request.reason()));
	}

	/** SUSPENDED면 사유(1~500자)가 필요하다. ACTIVE면 사유를 비운다. */
	public record ServiceStatusRequest(@NotNull PartnerServiceStatus status, @Size(max = 500) String reason) {
	}
}
