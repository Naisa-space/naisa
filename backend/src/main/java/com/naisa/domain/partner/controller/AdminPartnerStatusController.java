package com.naisa.domain.partner.controller;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.partner.domain.PartnerServiceStatus;
import com.naisa.domain.partner.service.PartnerProfile;
import com.naisa.domain.partner.service.PartnerProfileService;
import com.naisa.global.response.ApiResponse;

import jakarta.validation.Valid;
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

	@PatchMapping("/{companyId}/service-status")
	public ApiResponse<PartnerProfile> updateServiceStatus(@PathVariable @Positive Long companyId,
		@Valid @RequestBody ServiceStatusRequest request) {
		return ApiResponse.ok(profileService.updateServiceStatus(companyId, request.status(), request.reason()));
	}

	/** SUSPENDED면 사유(1~500자)가 필요하다. ACTIVE면 사유를 비운다. */
	public record ServiceStatusRequest(@NotNull PartnerServiceStatus status, @Size(max = 500) String reason) {
	}
}
