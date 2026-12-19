package com.naisa.domain.review.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.review.domain.ReviewText;
import com.naisa.domain.review.service.ReviewAnswerService;
import com.naisa.domain.review.service.ReviewPage;
import com.naisa.domain.review.service.ReviewView;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 업체가 받은 리뷰(이용 중인 업체 회원 전용) */
@RestController
@RequestMapping("/api/partner/reviews")
@RequiredArgsConstructor
@Validated
public class PartnerReviewController {

	private final ReviewAnswerService answerService;

	@GetMapping
	public ApiResponse<ReviewPage> list(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(required = false) Boolean answered, @RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(answerService.list(principal.userId(), answered, page, size));
	}

	/** 답변 작성·수정 */
	@PutMapping("/{reviewId}/answer")
	public ApiResponse<ReviewView> answer(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long reviewId, @Valid @RequestBody AnswerRequest request) {
		return ApiResponse.ok(answerService.answer(principal.userId(), reviewId, request.content()));
	}

	public record AnswerRequest(@NotBlank @Size(max = ReviewText.MAX_LENGTH) String content) {
	}
}
