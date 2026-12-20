package com.naisa.domain.review.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.review.service.ModeratedReview;
import com.naisa.domain.review.service.ReviewModerationService;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 관리자 리뷰 숨김. 경로(/api/admin/**)와 서비스 양쪽에서 ADMIN을 확인한다. */
@RestController
@RequiredArgsConstructor
@Validated
public class AdminReviewController {

	private final ReviewModerationService moderationService;

	/** 이미 숨긴 리뷰면 처음 결과를 돌려준다. */
	@PostMapping("/api/admin/reviews/{reviewId}/hide")
	public ApiResponse<ModeratedReview> hide(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long reviewId, @Valid @RequestBody HideRequest request) {
		return ApiResponse.ok(moderationService.hide(principal.userId(), reviewId, request.reason()));
	}

	public record HideRequest(@NotBlank @Size(max = 500) String reason) {
	}
}
