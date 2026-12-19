package com.naisa.domain.quote.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.service.PartnerAccessService;
import com.naisa.domain.partner.service.PartnerCoverage;
import com.naisa.domain.partner.service.PartnerDirectoryService;
import com.naisa.domain.quote.repository.PartnerQuoteRequestRepository;
import com.naisa.domain.quote.repository.PartnerQuoteRequestRepository.NewRequestRow;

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

	/** 지금 견적을 낼 수 있는 신규 요청. 휴업 중이거나 서비스 지역이 없으면 빈 목록이다. */
	@Transactional(readOnly = true)
	public RequestPage list(Long userId, PartnerRequestFilter condition, int page, int size) {
		PartnerRequestFilter filter = condition.validated();
		PartnerCoverage coverage = directoryService.findCoverage(accessService.requireOperable(userId).id());
		if (coverage.regions().isEmpty()) return new RequestPage(List.of(), page, size, 0, 0);
		var now = QuoteRequestService.now();
		long total = requestRepository.countNew(coverage, filter, now);
		return new RequestPage(requestRepository.findNew(coverage, filter, now, size, (long) page * size), page, size,
			total, (int) ((total + size - 1) / size));
	}

	public record RequestPage(List<NewRequestRow> content, int page, int size, long totalElements, int totalPages) {
	}
}
