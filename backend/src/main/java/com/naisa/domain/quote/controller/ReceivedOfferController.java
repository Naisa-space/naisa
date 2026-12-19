package com.naisa.domain.quote.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.quote.service.OfferFavorite;
import com.naisa.domain.quote.service.ReceivedOfferList;
import com.naisa.domain.quote.service.ReceivedOfferService;
import com.naisa.domain.quote.service.ReceivedOfferSort;
import com.naisa.domain.quote.service.ReceivedOfferView;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

/** 견적 요청이 받은 업체 견적(프로젝트 참여자) */
@RestController
@RequestMapping("/api/projects/{projectId}/quote-requests/{requestId}/offers")
@RequiredArgsConstructor
@Validated
public class ReceivedOfferController {

	private final ReceivedOfferService offerService;

	/** sort: PRICE(기본)·SUBMITTED·RATING */
	@GetMapping
	public ApiResponse<ReceivedOfferList> list(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long requestId,
		@RequestParam(defaultValue = "PRICE") ReceivedOfferSort sort) {
		return ApiResponse.ok(offerService.list(projectId, requestId, sort, principal.userId()));
	}

	/** 고른 견적 2~4개를 고른 순서대로 나란히 준다. */
	@GetMapping("/compare")
	public ApiResponse<List<ReceivedOfferView>> compare(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long requestId,
		@RequestParam List<Long> offerIds) {
		return ApiResponse.ok(offerService.compare(projectId, requestId, offerIds, principal.userId()));
	}

	/** 관심 등록. 이미 등록했으면 그대로 둔다. */
	@PutMapping("/{offerId}/favorite")
	public ApiResponse<OfferFavorite> addFavorite(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long requestId,
		@PathVariable @Positive Long offerId) {
		return ApiResponse.ok(offerService.setFavorite(projectId, requestId, offerId, principal.userId(), true));
	}

	/** 관심 해제. 등록하지 않았으면 그대로 둔다. */
	@DeleteMapping("/{offerId}/favorite")
	public ApiResponse<OfferFavorite> removeFavorite(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long requestId,
		@PathVariable @Positive Long offerId) {
		return ApiResponse.ok(offerService.setFavorite(projectId, requestId, offerId, principal.userId(), false));
	}

	@GetMapping("/{offerId}")
	public ApiResponse<ReceivedOfferView> get(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long requestId,
		@PathVariable @Positive Long offerId) {
		return ApiResponse.ok(offerService.get(projectId, requestId, offerId, principal.userId()));
	}
}
