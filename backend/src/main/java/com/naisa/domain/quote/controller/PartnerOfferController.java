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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.quote.domain.QuoteOfferState;
import com.naisa.domain.quote.domain.VehicleSize;
import com.naisa.domain.quote.service.OfferContent;
import com.naisa.domain.quote.service.OfferPrice;
import com.naisa.domain.quote.service.OfferTerms;
import com.naisa.domain.quote.service.OfferTransport;
import com.naisa.domain.quote.service.PartnerOfferRevision;
import com.naisa.domain.quote.service.PartnerOfferService;
import com.naisa.domain.quote.service.PartnerOfferService.OfferPage;
import com.naisa.domain.quote.service.PartnerOfferView;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 업체의 본인 견적. 업체는 로그인한 회원으로 정하며 업체 ID를 받지 않는다. */
@RestController
@RequestMapping("/api/partner")
@RequiredArgsConstructor
@Validated
public class PartnerOfferController {

	private final PartnerOfferService offerService;

	/** 견적 제출. 요청마다 한 번 낼 수 있고 그 뒤에는 수정한다. */
	@PostMapping("/quote-requests/{requestId}/offers")
	public ApiResponse<PartnerOfferView> submit(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long requestId, @Valid @RequestBody SubmitRequest request) {
		return ApiResponse.ok(offerService.submit(principal.userId(), requestId, request.submitKey(),
			request.offer().toContent(), request.offer().totalWon()));
	}

	/** 본인 업체가 낸 견적. state는 VALID·EXPIRED·WITHDRAWN, 비우면 전체 */
	@GetMapping("/quote-offers")
	public ApiResponse<OfferPage> list(@AuthenticationPrincipal NaisaOAuth2User principal,
		@RequestParam(required = false) QuoteOfferState state,
		@RequestParam(defaultValue = "0") @Min(0) int page,
		@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return ApiResponse.ok(offerService.list(principal.userId(), state, page, size));
	}

	@GetMapping("/quote-offers/{offerId}")
	public ApiResponse<PartnerOfferView> get(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long offerId) {
		return ApiResponse.ok(offerService.get(principal.userId(), offerId));
	}

	/** 견적 수정. 전체 내용과 화면에서 본 revision을 보낸다. */
	@PutMapping("/quote-offers/{offerId}")
	public ApiResponse<PartnerOfferView> update(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long offerId, @Valid @RequestBody UpdateRequest request) {
		return ApiResponse.ok(offerService.update(principal.userId(), offerId, request.revision(),
			request.offer().toContent(), request.offer().totalWon()));
	}

	/** 철회. 사유는 선택이며 되돌릴 수 없다. */
	@PostMapping("/quote-offers/{offerId}/withdraw")
	public ApiResponse<PartnerOfferView> withdraw(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long offerId, @Valid @RequestBody(required = false) WithdrawRequest request) {
		return ApiResponse.ok(offerService.withdraw(principal.userId(), offerId, request == null ? null : request.reason()));
	}

	public record WithdrawRequest(@Size(max = 255) String reason) {
	}

	@GetMapping("/quote-offers/{offerId}/revisions")
	public ApiResponse<List<PartnerOfferRevision>> revisions(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long offerId) {
		return ApiResponse.ok(offerService.revisions(principal.userId(), offerId));
	}

	public record UpdateRequest(@NotNull @Positive Integer revision, @NotNull @Valid OfferBody offer) {
	}

	public record SubmitRequest(@NotBlank String submitKey, @NotNull @Valid OfferBody offer) {
	}

	public record LineBody(@NotBlank @Size(max = 50) String name, @NotNull Long amountWon) {

		OfferPrice.Line toLine() {
			return new OfferPrice.Line(name, amountWon);
		}
	}

	public record ConditionalBody(@NotBlank @Size(max = 50) String name, @NotNull Long amountWon,
		@NotBlank @Size(max = 200) String condition) {
	}

	/** totalWon은 화면에서 확인한 총액이다. 서버 계산과 다르면 저장하지 않는다. 금액은 원 단위 정수 */
	public record OfferBody(@NotNull Long baseWon, @Size(max = 20) List<@NotNull @Valid LineBody> details,
		@Size(max = 20) List<@NotNull @Valid LineBody> fixedExtras, @NotNull Long totalWon,
		@Size(max = 20) List<@NotNull @Valid ConditionalBody> conditionalExtras,
		@Size(max = 20) List<@NotNull String> includedServices, @NotNull VehicleSize vehicleSize,
		@NotNull Integer vehicleCount, @NotNull Integer crewCount, @NotNull LocalDate validUntilDate) {

		OfferContent toContent() {
			return new OfferContent(new OfferPrice(baseWon, lines(details), lines(fixedExtras)),
				new OfferTransport(vehicleSize, vehicleCount, crewCount),
				new OfferTerms(includedServices, conditionalExtras == null ? List.of() : conditionalExtras.stream()
					.map(extra -> new OfferTerms.Conditional(extra.name(), extra.amountWon(), extra.condition())).toList()),
				validUntilDate);
		}

		private static List<OfferPrice.Line> lines(List<LineBody> lines) {
			return lines == null ? List.of() : lines.stream().map(LineBody::toLine).toList();
		}
	}
}
