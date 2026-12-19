package com.naisa.domain.review.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.review.domain.ReviewText;
import com.naisa.domain.review.service.CompanyReviewService;
import com.naisa.domain.review.service.MatchReview;
import com.naisa.domain.review.service.ReviewInput;
import com.naisa.domain.review.service.ReviewView;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 요청자의 업체 리뷰 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Validated
public class CompanyReviewController {

	private final CompanyReviewService reviewService;

	/** 매칭의 리뷰(참여자). 아직 없으면 review가 null이다. */
	@GetMapping("/projects/{projectId}/matches/{matchId}/review")
	public ApiResponse<MatchReview> getOfMatch(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long matchId) {
		return ApiResponse.ok(reviewService.getOfMatch(projectId, matchId, principal.userId()));
	}

	/** 작성(OWNER). 이사를 마친 매칭마다 한 번 */
	@PostMapping("/projects/{projectId}/matches/{matchId}/review")
	public ApiResponse<ReviewView> write(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long matchId,
		@Valid @RequestBody ReviewRequest request) {
		return ApiResponse.ok(reviewService.write(projectId, matchId, principal.userId(), request.toInput()));
	}

	public record ReviewRequest(@NotBlank @Size(max = ReviewText.MAX_LENGTH) String content) {

		ReviewInput toInput() {
			return new ReviewInput(content);
		}
	}
}
