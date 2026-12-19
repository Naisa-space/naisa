package com.naisa.domain.quote.service;

import java.util.List;

import org.springframework.stereotype.Component;

import com.naisa.domain.partner.service.PartnerDirectoryService;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.quote.domain.MatchAction;
import com.naisa.domain.quote.domain.MatchSide;
import com.naisa.domain.quote.domain.MovingMatch;
import com.naisa.domain.quote.domain.QuoteOffer;
import com.naisa.domain.quote.repository.MovingMatchRepository;
import com.naisa.domain.quote.repository.MovingMatchRepository.MatchRow;
import com.naisa.domain.quote.repository.PartnerQuoteRequestRepository;
import com.naisa.domain.quote.repository.QuoteOfferRepository;

import com.naisa.domain.review.service.CompanyRatingService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.ObjectMapper;

/** 매칭 응답을 만들고, 선택할 때 견적 조건을 고정한다. 조회 권한은 부르는 쪽이 먼저 확인한다. */
@Component
@RequiredArgsConstructor
class MatchViews {

	private final ProjectService projectService;
	private final QuoteRequestService requestService;
	private final PartnerQuoteRequestRepository requestRepository;
	private final QuoteOfferRepository offerRepository;
	private final MovingMatchRepository matchRepository;
	private final PartnerDirectoryService directoryService;
	private final CompanyRatingService ratingService;
	private final ObjectMapper objectMapper;

	/** @param actor 지금 매칭을 바꿀 수 있는 당사자. 보기만 하는 참여자면 null */
	MatchView view(MovingMatch match, MatchSide actor) {
		Long companyId = match.getCompanyId();
		OfferCompany company = OfferCompany.of(companyId, directoryService.findNames(List.of(companyId)).get(companyId),
			ratingService.find(companyId));
		MatchMove move = MatchMove.of(requestService.view(
			requestRepository.findByIds(List.of(match.getRequestId())).getFirst()));
		MatchOffer offer = MatchOffer.of(match, objectMapper.readValue(match.getOfferContent(), OfferContent.class));
		return MatchView.of(match, actor == MatchSide.COMPANY ? null : match.getProjectId(), company, offer, move,
			actor == null ? List.of() : MatchAction.allowedFor(match, actor), matchRepository.findEvents(match.getId()));
	}

	/** 확정된 매칭인지. 확정 전·종료된 매칭과 삭제된 프로젝트는 연락처·주소·배치도를 열지 않는다. */
	void requireContactOpen(MovingMatch match) {
		if (!match.getState().contactOpen() || !projectService.isActiveProject(match.getProjectId())) {
			throw new BusinessException(ErrorCode.MATCH_CONTACT_FORBIDDEN);
		}
	}

	CompanyContact companyContact(MovingMatch match) {
		requireContactOpen(match);
		var contact = directoryService.findContact(match.getCompanyId());
		return new CompanyContact(contact.name(), contact.representativeName(), contact.phone());
	}

	RequesterContact requesterContact(MovingMatch match) {
		requireContactOpen(match);
		QuoteRequestView request = requestService.view(
			requestRepository.findByIds(List.of(match.getRequestId())).getFirst());
		return new RequesterContact(match.getContactName(), match.getContactPhone(), request.origin(), request.destination());
	}

	/** 지금 견적 조건을 매칭에 옮겨 적는다. 요청 행을 잠근 뒤에 불러 업체의 수정과 섞이지 않게 한다. */
	void pin(MatchRow row, QuoteOffer offer) {
		OfferContent content = OfferContent.of(offer, offerRepository.findCosts(offer.id()),
			offerRepository.findServices(offer.id()));
		row.offerId = offer.id();
		row.offerRevision = offer.revision();
		row.offerTotalWon = offer.totalWon();
		row.offerValidUntil = offer.validUntil();
		row.offerContent = objectMapper.writeValueAsString(content);
	}
}
