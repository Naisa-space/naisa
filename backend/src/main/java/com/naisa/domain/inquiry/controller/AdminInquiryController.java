package com.naisa.domain.inquiry.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.admin.service.AdminPage;
import com.naisa.domain.inquiry.domain.Inquiry;
import com.naisa.domain.inquiry.domain.InquiryStatus;
import com.naisa.domain.inquiry.service.InquiryService;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 관리자 문의 관리. 경로(/api/admin/**)와 서비스 양쪽에서 ADMIN을 확인한다. */
@RestController
@RequestMapping("/api/admin/inquiries")
@RequiredArgsConstructor
@Validated
public class AdminInquiryController {

	private final InquiryService inquiryService;

	@GetMapping("/{inquiryId}/workspace/floor-plan-images/{imageId}")
	public ResponseEntity<byte[]> floorPlan(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long inquiryId, @PathVariable String imageId) {
		var content = inquiryService.floorPlan(principal.userId(), inquiryId, imageId);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
			.contentType(MediaType.parseMediaType(content.image().mimeType()))
			.header("X-Content-Type-Options", "nosniff").body(content.content());
	}

	@GetMapping("/{inquiryId}/workspace")
	public ResponseEntity<ApiResponse<InquiryService.InquiryWorkspace>> workspace(
		@AuthenticationPrincipal NaisaOAuth2User principal, @PathVariable @Positive Long inquiryId) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
			.body(ApiResponse.ok(inquiryService.workspace(principal.userId(), inquiryId)));
	}

	/** 최근 접수 순 */
	@GetMapping
	public ApiResponse<AdminPage<Inquiry>> list(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(required = false) InquiryStatus status,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(inquiryService.list(principal.userId(), status, page, size));
	}

	@GetMapping("/{inquiryId}")
	public ApiResponse<Inquiry> get(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long inquiryId) {
		return ApiResponse.ok(inquiryService.get(principal.userId(), inquiryId));
	}

	/** 처리 완료(RESOLVED)·다시 접수(RECEIVED). 메모는 관리자만 본다. */
	@PostMapping("/{inquiryId}/status")
	public ApiResponse<Inquiry> changeStatus(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long inquiryId, @Valid @RequestBody StatusRequest request) {
		return ApiResponse.ok(inquiryService.changeStatus(principal.userId(), inquiryId, request.status(), request.memo()));
	}

	public record StatusRequest(@NotNull InquiryStatus status, @Size(max = Inquiry.MEMO_MAX) String memo) {
	}
}
