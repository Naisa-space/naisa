package com.naisa.domain.quote.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.partner.domain.MovingServiceType;
import com.naisa.domain.partner.domain.ServiceRegion;
import com.naisa.domain.quote.service.PartnerQuoteInventory;
import com.naisa.domain.quote.service.PartnerQuoteLayout;
import com.naisa.domain.quote.service.PartnerQuoteRequestDetail;
import com.naisa.domain.quote.service.PartnerQuoteRequestService;
import com.naisa.domain.quote.service.PartnerQuoteRequestService.RequestPage;
import com.naisa.domain.quote.service.PartnerRequestFilter;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

/** 업체가 받은 견적 요청. /api/partner/** 는 승인·이용 중인 PARTNER만 들어온다(SecurityConfig). */
@RestController
@RequestMapping("/api/partner/quote-requests")
@RequiredArgsConstructor
@Validated
public class PartnerQuoteRequestController {

	private final PartnerQuoteRequestService requestService;

	/** 견적을 낼 수 있는 신규 요청(최근 게시 순). 지역·이사일·이사 유형으로 거른다. 날짜는 yyyy-MM-dd */
	@GetMapping
	public ApiResponse<RequestPage> list(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(required = false) ServiceRegion fromRegion,
		@RequestParam(required = false) ServiceRegion toRegion,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate moveDateFrom,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate moveDateTo,
		@RequestParam(required = false) MovingServiceType moveType,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(requestService.list(principal.userId(),
			new PartnerRequestFilter(fromRegion, toRegion, moveDateFrom, moveDateTo, moveType), page, size));
	}

	/** 요청 상세. 대상이 아니거나 마감된 요청은 404다. 주소는 시·도까지만 준다. */
	@GetMapping("/{requestId}")
	public ApiResponse<PartnerQuoteRequestDetail> get(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long requestId) {
		return ApiResponse.ok(requestService.get(principal.userId(), requestId));
	}

	/** 게시 시점에 고정한 이삿짐. 첨부하지 않았으면 data: null */
	@GetMapping("/{requestId}/inventory")
	public ApiResponse<PartnerQuoteInventory> inventory(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long requestId) {
		return ApiResponse.ok(requestService.inventory(principal.userId(), requestId));
	}

	/** 게시 시점에 고정한 배치도. 첨부하지 않았으면 data: null */
	@GetMapping("/{requestId}/layout")
	public ApiResponse<PartnerQuoteLayout> layout(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long requestId) {
		return ApiResponse.ok(requestService.layout(principal.userId(), requestId));
	}
}
