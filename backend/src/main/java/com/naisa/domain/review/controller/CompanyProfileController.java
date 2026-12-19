package com.naisa.domain.review.controller;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.review.service.CompanyProfileService;
import com.naisa.domain.review.service.CompanyProfileView;
import com.naisa.domain.review.service.ReviewPage;
import com.naisa.global.response.ApiResponse;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

/** 로그인한 회원이 보는 업체 프로필과 리뷰. 업체 전용 경로(/api/partner/**)와 따로 둔다. */
@RestController
@RequestMapping("/api/partner-companies/{companyId}")
@RequiredArgsConstructor
@Validated
public class CompanyProfileController {

	private final CompanyProfileService profileService;

	@GetMapping
	public ApiResponse<CompanyProfileView> get(@PathVariable @Positive Long companyId) {
		return ApiResponse.ok(profileService.get(companyId));
	}

	@GetMapping("/reviews")
	public ApiResponse<ReviewPage> reviews(@PathVariable @Positive Long companyId,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(profileService.reviews(companyId, page, size));
	}
}
