package com.naisa.domain.quote.service;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.service.PartnerDirectoryService;
import com.naisa.domain.quote.domain.OfferCost;
import com.naisa.domain.quote.domain.QuoteOffer;
import com.naisa.domain.quote.domain.QuoteRequest;
import com.naisa.domain.quote.repository.QuoteOfferRepository;
import com.naisa.domain.quote.repository.QuoteOfferRepository.ReceivedCost;
import com.naisa.domain.quote.repository.QuoteOfferRepository.ReceivedServiceCode;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 요청자가 받은 견적. 견적 요청을 볼 수 있는 프로젝트 참여자만 읽고, 항상 그 요청의 견적 안에서만 찾는다.
 */
@Service
@RequiredArgsConstructor
public class ReceivedOfferService {

	private final QuoteRequestService requestService;
	private final QuoteOfferRepository offerRepository;
	private final PartnerDirectoryService directoryService;

	/** 제출 순 목록. 만료·철회한 견적도 상태와 함께 준다. 작성 중 요청이면 비어 있다. */
	@Transactional
	public ReceivedOfferList list(Long projectId, Long requestId, Long userId) {
		QuoteRequest request = requestService.findVisible(projectId, requestId, userId);
		LocalDateTime now = QuoteRequestService.now();
		return new ReceivedOfferList(request.getStatus(), request.getClosesAt(), received(requestId).stream()
			.map(offer -> ReceivedOfferSummary.of(offer, now)).toList());
	}

	/** 그 요청이 받은 견적 하나. 다른 요청의 견적이면 없는 것으로 본다. */
	@Transactional
	public ReceivedOfferView get(Long projectId, Long requestId, Long offerId, Long userId) {
		requestService.findVisible(projectId, requestId, userId);
		return received(requestId).stream().filter(received -> received.offer().id().equals(offerId)).findFirst()
			.map(received -> ReceivedOfferView.of(received, QuoteRequestService.now()))
			.orElseThrow(() -> new BusinessException(ErrorCode.OFFER_NOT_FOUND));
	}

	/** 요청이 받은 견적 전체. 비용·서비스·업체 이름은 한 번씩만 읽는다. */
	private List<ReceivedOffer> received(Long requestId) {
		List<QuoteOffer> offers = offerRepository.findAllReceived(requestId);
		if (offers.isEmpty()) return List.of();
		Map<Long, List<OfferCost>> costs = offerRepository.findReceivedCosts(requestId).stream()
			.collect(groupingBy(ReceivedCost::offerId, mapping(
				cost -> new OfferCost(cost.kind(), cost.name(), cost.amountWon(), cost.conditionText()), toList())));
		Map<Long, List<String>> services = offerRepository.findReceivedServices(requestId).stream()
			.collect(groupingBy(ReceivedServiceCode::offerId, mapping(ReceivedServiceCode::serviceCode, toList())));
		Map<Long, String> names = directoryService.findNames(offers.stream().map(QuoteOffer::companyId).toList());
		return offers.stream().sorted(Comparator.comparing(QuoteOffer::submittedAt).thenComparing(QuoteOffer::id))
			.map(offer -> new ReceivedOffer(offer, new OfferCompany(names.get(offer.companyId()), null),
				OfferContent.of(offer, costs.getOrDefault(offer.id(), List.of()),
					services.getOrDefault(offer.id(), List.of()))))
			.toList();
	}
}
