package com.naisa.domain.quote.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.quote.domain.ParkingCondition;
import com.naisa.domain.quote.domain.PreferredTime;
import com.naisa.domain.quote.service.QuoteAttachmentService;
import com.naisa.domain.quote.service.QuoteInventory;
import com.naisa.domain.quote.service.QuoteLayout;
import com.naisa.domain.quote.service.QuoteLocation;
import com.naisa.domain.quote.service.QuoteSchedule;
import com.naisa.domain.quote.service.QuoteServiceSelection;
import com.naisa.domain.quote.service.QuoteSiteCondition;
import com.naisa.domain.quote.service.QuoteTargets;
import com.naisa.domain.quote.service.QuoteRequestService;
import com.naisa.domain.quote.service.QuoteRequestSummary;
import com.naisa.domain.quote.service.QuoteRequestService.Attachments;
import com.naisa.domain.quote.service.QuoteRequestService.QuoteDraft;
import com.naisa.domain.quote.service.QuoteRequestView;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 프로젝트의 이사 견적 요청 */
@RestController
@RequestMapping("/api/projects/{projectId}/quote-requests")
@RequiredArgsConstructor
@Validated
public class QuoteRequestController {

	private final QuoteRequestService requestService;
	private final QuoteAttachmentService attachmentService;

	/** 작성 시작. 같은 createKey 재시도·작성 중 요청이 있으면 기존 요청을 돌려준다. */
	@PostMapping
	public ApiResponse<QuoteRequestView> create(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @Valid @RequestBody CreateRequest request) {
		return ApiResponse.ok(requestService.create(projectId, principal.userId(), request.createKey()));
	}

	/** 내 프로젝트의 견적 요청 목록(최근 순) */
	@GetMapping
	public ApiResponse<List<QuoteRequestSummary>> list(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId) {
		return ApiResponse.ok(requestService.list(projectId, principal.userId()));
	}

	/** 이어서 작성할 작성 중 요청. 없으면 data: null */
	@GetMapping("/draft")
	public ApiResponse<QuoteRequestView> draft(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId) {
		return ApiResponse.ok(requestService.findDraft(projectId, principal.userId()));
	}

	@GetMapping("/{requestId}")
	public ApiResponse<QuoteRequestView> get(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long requestId) {
		return ApiResponse.ok(requestService.get(projectId, requestId, principal.userId()));
	}

	/** 첨부할 이삿짐. 작성 중이면 지금 목록, 게시 뒤에는 고정본. 첨부하지 않으면 data: null */
	@GetMapping("/{requestId}/inventory")
	public ApiResponse<QuoteInventory> inventory(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long requestId) {
		return ApiResponse.ok(attachmentService.inventory(projectId, requestId, principal.userId()));
	}

	/** 첨부할 배치도. 작성 중이면 지금 배치, 게시 뒤에는 고정한 저장 버전. 첨부하지 않으면 data: null */
	@GetMapping("/{requestId}/layout")
	public ApiResponse<QuoteLayout> layout(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long requestId) {
		return ApiResponse.ok(attachmentService.layout(projectId, requestId, principal.userId()));
	}

	/** 게시(OWNER). 이미 게시됐으면 그대로 돌려준다. */
	@PostMapping("/{requestId}/publish")
	public ApiResponse<QuoteRequestView> publish(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long requestId) {
		return ApiResponse.ok(requestService.publish(projectId, requestId, principal.userId()));
	}

	/** 대상 업체(출발지 지역 기준). 지역 코드·이사 유형만 쓴다. */
	@GetMapping("/{requestId}/targets")
	public ApiResponse<QuoteTargets> targets(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long requestId) {
		return ApiResponse.ok(attachmentService.targets(projectId, requestId, principal.userId()));
	}

	/** 취소(OWNER). 사유는 선택 */
	@PostMapping("/{requestId}/cancel")
	public ApiResponse<QuoteRequestView> cancel(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long requestId,
		@Valid @RequestBody(required = false) CancelRequest request) {
		return ApiResponse.ok(requestService.cancel(projectId, requestId, principal.userId(),
			request == null ? null : request.reason()));
	}

	/** 재요청(OWNER). 마감·취소된 요청을 바탕으로 새 작성 중 요청을 만든다. */
	@PostMapping("/{requestId}/re-request")
	public ApiResponse<QuoteRequestView> reRequest(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long requestId,
		@Valid @RequestBody CreateRequest request) {
		return ApiResponse.ok(requestService.reRequest(projectId, requestId, principal.userId(), request.createKey()));
	}

	public record CancelRequest(@Size(max = 255) String reason) {
	}

	/** 임시 저장. 보낸 항목만 바꾼다. */
	@PutMapping("/{requestId}")
	public ApiResponse<QuoteRequestView> saveDraft(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long requestId,
		@Valid @RequestBody DraftRequest request) {
		return ApiResponse.ok(requestService.saveDraft(projectId, requestId, principal.userId(), request.toDraft()));
	}

	public record LocationRequest(@Size(max = 5) String postalCode, @Size(max = 255) String address,
		@Size(max = 100) String addressDetail, @Size(max = 16) String regionCode) {

		QuoteLocation toLocation() {
			return new QuoteLocation(postalCode, address, addressDetail, regionCode);
		}
	}

	/** 날짜는 yyyy-MM-dd(한국 날짜) */
	public record ScheduleRequest(LocalDate moveDate, PreferredTime preferredTime) {
	}

	public record ConditionRequest(Integer floor, Boolean elevator, ParkingCondition parking) {

		QuoteSiteCondition toCondition() {
			return new QuoteSiteCondition(floor, elevator, parking);
		}
	}

	/** 코드는 GET /api/partner-options의 moveTypes·serviceOptions */
	public record ServicesRequest(@Size(max = 32) String moveType, @Size(max = 20) List<String> serviceOptions) {
	}

	public record AttachmentsRequest(boolean includeInventory, boolean attachLayout) {
	}

	public record DraftRequest(@Valid LocationRequest origin, @Valid LocationRequest destination,
		ConditionRequest originCondition, ConditionRequest destinationCondition, ScheduleRequest schedule,
		@Valid ServicesRequest services, @Size(max = 1000) String memo, AttachmentsRequest attachments) {

		QuoteDraft toDraft() {
			return new QuoteDraft(origin == null ? null : origin.toLocation(),
				destination == null ? null : destination.toLocation(),
				originCondition == null ? null : originCondition.toCondition(),
				destinationCondition == null ? null : destinationCondition.toCondition(),
				schedule == null ? null : new QuoteSchedule(schedule.moveDate(), schedule.preferredTime()),
				services == null ? null : new QuoteServiceSelection(services.moveType(), services.serviceOptions()), memo,
				attachments == null ? null : new Attachments(attachments.includeInventory(), attachments.attachLayout()));
		}
	}

	public record CreateRequest(@NotBlank String createKey) {
	}
}
