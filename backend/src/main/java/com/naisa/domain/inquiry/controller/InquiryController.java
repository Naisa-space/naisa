package com.naisa.domain.inquiry.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.inquiry.domain.Inquiry;
import com.naisa.domain.inquiry.domain.InquiryCategory;
import com.naisa.domain.inquiry.service.InquiryReceipt;
import com.naisa.domain.inquiry.service.InquiryService;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 문의·피드백 접수. 로그인하지 않아도 보낼 수 있고, 로그인했으면 회원 번호를 함께 남긴다. */
@RestController
@RequiredArgsConstructor
public class InquiryController {

	private final InquiryService inquiryService;

	@PostMapping("/api/inquiries")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<InquiryReceipt> submit(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody InquiryRequest request, HttpServletRequest http) {
		return ApiResponse.ok(inquiryService.submit(principal == null ? null : principal.userId(), http.getRemoteAddr(),
			request.category(), request.title(), request.content(), request.email()));
	}

	/** 이메일은 답변을 받고 싶을 때만 적는다. */
	public record InquiryRequest(@NotNull InquiryCategory category,
		@NotBlank @Size(max = Inquiry.TITLE_MAX) String title,
		@NotBlank @Size(max = Inquiry.CONTENT_MAX) String content,
		@Email @Size(max = Inquiry.EMAIL_MAX) String email) {
	}
}
