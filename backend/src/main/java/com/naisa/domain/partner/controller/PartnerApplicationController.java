package com.naisa.domain.partner.controller;

import java.io.IOException;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.partner.domain.PartnerDocumentType;
import com.naisa.domain.partner.service.PartnerApplicationService;
import com.naisa.domain.partner.service.PartnerDocumentService;
import com.naisa.domain.partner.service.PartnerApplicationView;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 로그인한 회원 본인의 업체 가입 신청. 경로에 업체 ID를 받지 않아 다른 회원의 신청에 닿지 않는다. */
@RestController
@RequestMapping("/api/partner-applications/me")
@RequiredArgsConstructor
@Validated
public class PartnerApplicationController {

	private final PartnerApplicationService applicationService;
	private final PartnerDocumentService documentService;

	/** 신청이 없으면 {@code data: null} */
	@GetMapping
	public ApiResponse<PartnerApplicationView> getMine(@AuthenticationPrincipal NaisaOAuth2User principal) {
		return ApiResponse.ok(applicationService.getMine(principal.userId()).orElse(null));
	}

	@PostMapping
	public ApiResponse<PartnerApplicationView> start(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody StartRequest request) {
		return ApiResponse.ok(applicationService.start(principal.userId(), request.companyName()));
	}

	/** 사업자 정보 저장. 작성 중·반려 상태에서만 고칠 수 있다. */
	@PutMapping
	public ApiResponse<PartnerApplicationView> updateBusinessInfo(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody BusinessInfoRequest request) {
		return ApiResponse.ok(applicationService.updateBusinessInfo(principal.userId(),
			new PartnerApplicationService.BusinessInfo(request.name(), request.businessNumber(),
				request.representativeName(), request.phone(), request.businessAddress(), request.introduction())));
	}

	/**
	 * 증빙 파일 업로드. 본문은 파일 그대로(멀티파트 아님)이고 PDF·JPG·PNG, 10MB 이하다.
	 * 형식은 파일 내용으로 판단하며 Content-Type은 믿지 않는다.
	 */
	@PostMapping("/documents")
	public ApiResponse<PartnerApplicationView> uploadDocument(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam PartnerDocumentType type, @RequestParam(required = false) @Size(max = 255) String fileName,
		HttpServletRequest request) throws IOException {
		byte[] content = PartnerDocumentResponses.readAtMost(request.getInputStream(), request.getContentLengthLong());
		return ApiResponse.ok(documentService.upload(principal.userId(), type, fileName, content));
	}

	@GetMapping("/documents/{documentId}")
	public ResponseEntity<byte[]> downloadDocument(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long documentId) {
		return PartnerDocumentResponses.download(documentService.downloadMine(principal.userId(), documentId));
	}

	/** 관리자 심사 요청. 이미 심사 중이면 그대로 돌려준다. */
	@PostMapping("/submit")
	public ApiResponse<PartnerApplicationView> submit(@AuthenticationPrincipal NaisaOAuth2User principal) {
		return ApiResponse.ok(applicationService.submit(principal.userId()));
	}

	@DeleteMapping("/documents/{documentId}")
	public ApiResponse<PartnerApplicationView> deleteDocument(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long documentId) {
		return ApiResponse.ok(documentService.deleteMine(principal.userId(), documentId));
	}

	public record BusinessInfoRequest(
		@NotBlank @Size(max = 100) String name,
		@NotBlank @Size(max = 20) String businessNumber,
		@NotBlank @Size(max = 50) String representativeName,
		@NotBlank @Size(max = 20) String phone,
		@NotBlank @Size(max = 255) String businessAddress,
		@Size(max = 1000) String introduction) {
	}

	/** 역할·승인 상태 필드는 없다. 알 수 없는 필드는 무시한다. */
	public record StartRequest(@NotBlank @Size(max = 100) String companyName) {
	}
}
