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
import com.naisa.domain.quote.service.QuoteLocation;
import com.naisa.domain.quote.service.QuoteSchedule;
import com.naisa.domain.quote.service.QuoteServiceSelection;
import com.naisa.domain.quote.service.QuoteSiteCondition;
import com.naisa.domain.quote.service.QuoteRequestService;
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

	/** 작성 시작. 같은 createKey 재시도·작성 중 요청이 있으면 기존 요청을 돌려준다. */
	@PostMapping
	public ApiResponse<QuoteRequestView> create(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @Valid @RequestBody CreateRequest request) {
		return ApiResponse.ok(requestService.create(projectId, principal.userId(), request.createKey()));
	}

	@GetMapping("/{requestId}")
	public ApiResponse<QuoteRequestView> get(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long requestId) {
		return ApiResponse.ok(requestService.get(projectId, requestId, principal.userId()));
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

	public record DraftRequest(@Valid LocationRequest origin, @Valid LocationRequest destination,
		ConditionRequest originCondition, ConditionRequest destinationCondition, ScheduleRequest schedule,
		@Valid ServicesRequest services, @Size(max = 1000) String memo) {

		QuoteDraft toDraft() {
			return new QuoteDraft(origin == null ? null : origin.toLocation(),
				destination == null ? null : destination.toLocation(),
				originCondition == null ? null : originCondition.toCondition(),
				destinationCondition == null ? null : destinationCondition.toCondition(),
				schedule == null ? null : new QuoteSchedule(schedule.moveDate(), schedule.preferredTime()),
				services == null ? null : new QuoteServiceSelection(services.moveType(), services.serviceOptions()), memo);
		}
	}

	public record CreateRequest(@NotBlank String createKey) {
	}
}
