package com.naisa.domain.partner.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.partner.domain.PartnerApprovalStatus;
import com.naisa.domain.partner.service.PartnerApplicationView;
import com.naisa.domain.partner.service.PartnerDocumentService;
import com.naisa.domain.partner.service.PartnerReviewService;
import com.naisa.domain.partner.service.PartnerReviewService.ReviewDetail;
import com.naisa.domain.partner.service.PartnerReviewService.ReviewPage;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 관리자 업체 가입 심사. /api/admin/** 은 DB 역할이 ADMIN인 회원만 들어온다(SecurityConfig). */
@RestController
@RequestMapping("/api/admin/partner-applications")
@RequiredArgsConstructor
@Validated
public class AdminPartnerController {

	private final PartnerReviewService reviewService;
	private final PartnerDocumentService documentService;

	/** status를 비우면 작성 중(DRAFT)을 뺀 전체. 제출 시각이 이른 순 */
	@GetMapping
	public ApiResponse<ReviewPage> list(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(required = false) PartnerApprovalStatus status,
		@RequestParam(required = false) @Size(max = 100) String q,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(reviewService.list(principal.userId(), status, q, page, size));
	}

	@GetMapping("/{companyId}")
	public ApiResponse<ReviewDetail> get(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long companyId) {
		return ApiResponse.ok(reviewService.detail(companyId, principal.userId()));
	}

	@GetMapping("/{companyId}/documents/{documentId}")
	public ResponseEntity<byte[]> downloadDocument(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long companyId, @PathVariable @Positive Long documentId) {
		reviewService.get(companyId, principal.userId());
		return PartnerDocumentResponses.download(documentService.downloadForReview(companyId, documentId));
	}

	@PostMapping("/{companyId}/approve")
	public ApiResponse<PartnerApplicationView> approve(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long companyId) {
		return ApiResponse.ok(reviewService.approve(companyId, principal.userId()));
	}

	@PostMapping("/{companyId}/reject")
	public ApiResponse<PartnerApplicationView> reject(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long companyId, @Valid @RequestBody RejectRequest request) {
		return ApiResponse.ok(reviewService.reject(companyId, principal.userId(), request.reason()));
	}

	public record RejectRequest(@NotBlank @Size(max = 500) String reason) {
	}
}
