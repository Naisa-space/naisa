package com.naisa.domain.quote.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.service.PartnerAccessService;
import com.naisa.domain.partner.service.PartnerCoverage;
import com.naisa.domain.partner.service.PartnerDirectoryService;
import com.naisa.domain.quote.domain.QuoteRequest;
import com.naisa.domain.quote.domain.QuoteRequestStatus;
import com.naisa.domain.quote.repository.PartnerQuoteRequestRepository;
import com.naisa.domain.quote.repository.PartnerQuoteRequestRepository.NewRequestRow;
import com.naisa.domain.quote.repository.QuoteOfferRepository;
import com.naisa.domain.workspace.service.LayoutVersionSnapshotService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 이사업체가 보는 견적 요청. 업체는 로그인한 회원으로 찾고, 대상 여부는 15단계 대상 업체 규칙
 * (승인·이용·영업 중 + 출발지 지역 + 이사 유형)을 조회할 때마다 다시 확인한다.
 */
@Service
@RequiredArgsConstructor
public class PartnerQuoteRequestService {

	private final PartnerAccessService accessService;
	private final PartnerDirectoryService directoryService;
	private final PartnerQuoteRequestRepository requestRepository;
	private final QuoteRequestService quoteRequestService;
	private final QuoteSnapshotService snapshotService;
	private final QuoteOfferRepository offerRepository;
	private final LayoutVersionSnapshotService layoutService;

	/** 지금 견적을 낼 수 있는 신규 요청(이미 낸 요청은 내 견적 목록에서 본다). 휴업 중이거나 서비스 지역이 없으면 빈 목록이다. */
	@Transactional(readOnly = true)
	public RequestPage list(Long userId, PartnerRequestFilter condition, int page, int size) {
		PartnerRequestFilter filter = condition.validated();
		Long companyId = accessService.requireOperable(userId).id();
		PartnerCoverage coverage = directoryService.findCoverage(companyId);
		if (coverage.regions().isEmpty()) return new RequestPage(List.of(), page, size, 0, 0);
		var now = QuoteRequestService.now();
		long total = requestRepository.countNew(companyId, coverage, filter, now);
		return new RequestPage(requestRepository.findNew(companyId, coverage, filter, now, size, (long) page * size),
			page, size, total, (int) ((total + size - 1) / size));
	}

	@Transactional(readOnly = true)
	public PartnerQuoteRequestDetail get(Long userId, Long requestId) {
		Long companyId = accessService.requireOperable(userId).id();
		QuoteRequest request = findVisible(companyId, requestId);
		LocalDateTime now = QuoteRequestService.now();
		return PartnerQuoteRequestDetail.of(quoteRequestService.view(request), statusAt(request, now),
			offerRepository.findByRequest(requestId, companyId)
				.map(offer -> new PartnerQuoteRequestDetail.MyOffer(offer.id(), offer.stateAt(now))).orElse(null));
	}

	/** 게시 시점에 고정한 이삿짐. 첨부하지 않은 요청이면 null */
	@Transactional(readOnly = true)
	public PartnerQuoteInventory inventory(Long userId, Long requestId) {
		QuoteRequest request = findVisible(accessService.requireOperable(userId).id(), requestId);
		QuoteInventory snapshot = request.isIncludeInventory()
			? snapshotService.readInventory(request.getInventorySnapshot()) : null;
		return snapshot == null ? null : PartnerQuoteInventory.of(snapshot);
	}

	/** 게시 시점에 고정한 배치도. 첨부하지 않은 요청이면 null. 지금 워크스페이스 배치는 읽지 않는다. */
	@Transactional(readOnly = true)
	public PartnerQuoteLayout layout(Long userId, Long requestId) {
		QuoteRequest request = findVisible(accessService.requireOperable(userId).id(), requestId);
		if (!request.isAttachLayout() || request.getLayoutVersionId() == null) return null;
		var snapshot = layoutService.getSharedSnapshot(request.getProjectId(), request.getLayoutVersionId());
		return PartnerQuoteLayout.of(snapshot.version().createdAt(), snapshot.pages());
	}

	/** 모집 중이고 지금 대상인 업체만 본다. 그 밖에는 요청이 있다는 사실도 알리지 않는다. */
	QuoteRequest findVisible(Long companyId, Long requestId) {
		return requestRepository.findPublished(requestId)
			.filter(request -> statusAt(request, QuoteRequestService.now()) == QuoteRequestStatus.OPEN)
			.filter(request -> directoryService.isEligible(companyId, request.getFromRegion(), request.getMoveType()))
			.orElseThrow(() -> new BusinessException(ErrorCode.QUOTE_NOT_FOUND));
	}

	/** 마감 정리 작업이 돌기 전이라도 마감 시각이 지났으면 CLOSED로 본다. */
	static QuoteRequestStatus statusAt(QuoteRequest request, LocalDateTime now) {
		return request.getStatus() == QuoteRequestStatus.OPEN && !request.getClosesAt().isAfter(now)
			? QuoteRequestStatus.CLOSED : request.getStatus();
	}

	public record RequestPage(List<NewRequestRow> content, int page, int size, long totalElements, int totalPages) {
	}
}
