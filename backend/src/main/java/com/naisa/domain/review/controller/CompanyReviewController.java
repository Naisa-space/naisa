package com.naisa.domain.review.controller;

import java.math.BigDecimal;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.review.domain.Rating;
import com.naisa.domain.review.domain.ReviewText;
import com.naisa.domain.review.service.CompanyReviewService;
import com.naisa.domain.review.service.MatchReview;
import com.naisa.domain.review.service.ReviewInput;
import com.naisa.domain.review.service.ReviewView;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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

	/** 수정(작성자) */
	@PutMapping("/reviews/{reviewId}")
	public ApiResponse<ReviewView> update(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long reviewId, @Valid @RequestBody ReviewRequest request) {
		return ApiResponse.ok(reviewService.update(reviewId, principal.userId(), request.toInput()));
	}

	/** 삭제(작성자). 지운 뒤 같은 매칭에 다시 쓸 수 있다. */
	@DeleteMapping("/reviews/{reviewId}")
	public ApiResponse<Void> delete(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long reviewId) {
		reviewService.delete(reviewId, principal.userId());
		return ApiResponse.ok(null);
	}

	/** 평점을 정수로 바로 받으면 4.5가 4로 잘려 저장되므로, 소수로 받아 정수인지 확인한다. */
	public record ReviewRequest(@NotNull @Digits(integer = 1, fraction = 0) @Min(Rating.MIN) @Max(Rating.MAX) BigDecimal rating,
		@NotBlank @Size(max = ReviewText.MAX_LENGTH) String content) {

		ReviewInput toInput() {
			return new ReviewInput(rating.intValueExact(), content);
		}
	}
}
