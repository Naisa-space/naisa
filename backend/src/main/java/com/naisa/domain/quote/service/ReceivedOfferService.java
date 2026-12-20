package com.naisa.domain.quote.service;

import static java.util.function.Function.identity;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toMap;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.service.PartnerDirectoryService;
import com.naisa.domain.quote.domain.OfferCost;
import com.naisa.domain.quote.domain.QuoteOffer;
import com.naisa.domain.quote.domain.QuoteOfferState;
import com.naisa.domain.quote.domain.QuoteRequest;
import com.naisa.domain.quote.repository.QuoteOfferRepository;
import com.naisa.domain.quote.repository.QuoteOfferRepository.ReceivedCost;
import com.naisa.domain.quote.repository.QuoteOfferRepository.ReceivedServiceCode;
import com.naisa.domain.review.domain.CompanyRating;
import com.naisa.domain.review.service.CompanyRatingService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 요청자가 받은 견적. 견적 요청을 볼 수 있는 프로젝트 참여자만 읽고, 항상 그 요청의 견적 안에서만 찾는다.
 */
@Service
@RequiredArgsConstructor
public class ReceivedOfferService {

	static final int MIN_COMPARE = 2;
	static final int MAX_COMPARE = 4;

	private final QuoteRequestService requestService;
	private final QuoteOfferRepository offerRepository;
	private final PartnerDirectoryService directoryService;
	private final CompanyRatingService ratingService;

	/** 고른 기준으로 정렬한 목록. 만료·철회한 견적도 상태와 함께 준다. 작성 중 요청이면 비어 있다. */
	@Transactional
	public ReceivedOfferList list(Long projectId, Long requestId, ReceivedOfferSort sort, Long userId) {
		QuoteRequest request = requestService.findVisible(projectId, requestId, userId);
		LocalDateTime now = QuoteRequestService.now();
		List<ReceivedOfferSummary> offers = received(requestId, userId).stream()
			.map(offer -> ReceivedOfferSummary.of(offer, now)).sorted(sort.order()).toList();
		return new ReceivedOfferList(request.getStatus(), request.getClosesAt(),
			OfferStateCounts.of(offers.stream().map(ReceivedOfferSummary::state).toList()), stats(offers), offers);
	}

	/** 그 요청이 받은 견적 하나. 다른 요청의 견적이면 없는 것으로 본다. */
	@Transactional
	public ReceivedOfferView get(Long projectId, Long requestId, Long offerId, Long userId) {
		requestService.findVisible(projectId, requestId, userId);
		return received(requestId, userId).stream().filter(received -> received.offer().id().equals(offerId)).findFirst()
			.map(received -> ReceivedOfferView.of(received, QuoteRequestService.now()))
			.orElseThrow(() -> new BusinessException(ErrorCode.OFFER_NOT_FOUND));
	}

	/**
	 * 고른 견적의 비용·서비스·조건을 나란히 볼 수 있게 한꺼번에 준다. 고른 순서를 지키고 만료·철회한 견적도 상태와 함께 담는다.
	 * 하나라도 그 요청의 견적이 아니면 404다.
	 */
	@Transactional
	public List<ReceivedOfferView> compare(Long projectId, Long requestId, List<Long> offerIds, Long userId) {
		requestService.findVisible(projectId, requestId, userId);
		List<Long> ids = offerIds.stream().distinct().toList();
		if (ids.size() < MIN_COMPARE || ids.size() > MAX_COMPARE) {
			throw new BusinessException(ErrorCode.INVALID_INPUT,
				"견적은 " + MIN_COMPARE + "개 이상 " + MAX_COMPARE + "개 이하로 비교할 수 있습니다.");
		}
		Map<Long, ReceivedOffer> offers = received(requestId, userId).stream()
			.collect(toMap(received -> received.offer().id(), identity()));
		if (!offers.keySet().containsAll(ids)) throw new BusinessException(ErrorCode.OFFER_NOT_FOUND);
		LocalDateTime now = QuoteRequestService.now();
		return ids.stream().map(id -> ReceivedOfferView.of(offers.get(id), now)).toList();
	}

	/**
	 * 로그인한 회원의 관심 표시를 켜거나 끈다. 견적을 볼 수 있는 참여자면 누구나 자기 표시만 바꾼다.
	 * 이미 그 상태면 그대로 둔다. 동시에 켜도 PK가 하나만 남긴다.
	 */
	@Transactional
	public OfferFavorite setFavorite(Long projectId, Long requestId, Long offerId, Long userId, boolean favorite) {
		requestService.findVisible(projectId, requestId, userId);
		if (offerRepository.findAllReceived(requestId).stream().noneMatch(offer -> offer.id().equals(offerId))) {
			throw new BusinessException(ErrorCode.OFFER_NOT_FOUND);
		}
		if (favorite) {
			try {
				offerRepository.insertFavorite(offerId, userId, QuoteRequestService.now());
			}
			catch (DuplicateKeyException exception) {
				// 이미 관심 견적이다.
			}
		}
		else {
			offerRepository.deleteFavorite(offerId, userId);
		}
		return new OfferFavorite(offerId, favorite);
	}

	private static OfferPriceStats stats(List<ReceivedOfferSummary> offers) {
		return OfferPriceStats.of(offers.stream().filter(offer -> offer.state() == QuoteOfferState.VALID)
			.map(ReceivedOfferSummary::totalWon).toList());
	}

	/** 요청이 받은 견적 전체. 비용·서비스·업체 이름·평점은 한 번씩만 읽는다. */
	private List<ReceivedOffer> received(Long requestId, Long userId) {
		List<QuoteOffer> offers = offerRepository.findAllReceived(requestId);
		if (offers.isEmpty()) return List.of();
		Map<Long, List<OfferCost>> costs = offerRepository.findReceivedCosts(requestId).stream()
			.collect(groupingBy(ReceivedCost::offerId, mapping(
				cost -> new OfferCost(cost.kind(), cost.name(), cost.amountWon(), cost.conditionText()), toList())));
		Map<Long, List<String>> services = offerRepository.findReceivedServices(requestId).stream()
			.collect(groupingBy(ReceivedServiceCode::offerId, mapping(ReceivedServiceCode::serviceCode, toList())));
		List<Long> companyIds = offers.stream().map(QuoteOffer::companyId).toList();
		Map<Long, String> names = directoryService.findNames(companyIds);
		Map<Long, CompanyRating> ratings = ratingService.findAll(companyIds);
		Set<Long> favorites = Set.copyOf(offerRepository.findFavorites(requestId, userId));
		return offers.stream().map(offer -> new ReceivedOffer(offer,
				OfferCompany.of(offer.companyId(), names.get(offer.companyId()), ratings.get(offer.companyId())),
				OfferContent.of(offer, costs.getOrDefault(offer.id(), List.of()),
					services.getOrDefault(offer.id(), List.of())), favorites.contains(offer.id()))).toList();
	}
}
