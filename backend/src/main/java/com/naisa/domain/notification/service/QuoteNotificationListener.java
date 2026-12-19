package com.naisa.domain.notification.service;

import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.naisa.domain.notification.domain.NotificationTarget;
import com.naisa.domain.notification.domain.NotificationType;
import com.naisa.domain.partner.repository.PartnerDirectoryRepository.EligiblePartner;
import com.naisa.domain.partner.service.PartnerDirectoryService;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.quote.domain.MatchChanged;
import com.naisa.domain.quote.domain.MatchSide;
import com.naisa.domain.quote.domain.OfferSubmitted;
import com.naisa.domain.quote.domain.QuoteRequestPublished;

import lombok.RequiredArgsConstructor;

/**
 * 견적 도메인의 사건을 받을 사람별 알림으로 바꾼다. 사건을 낸 트랜잭션 안에서 저장하므로
 * 상태만 바뀌고 알림이 빠지거나, 되돌려진 변경의 알림이 남는 일이 없다.
 */
@Component
@RequiredArgsConstructor
class QuoteNotificationListener {

	private final NotificationService notificationService;
	private final PartnerDirectoryService directoryService;
	private final ProjectService projectService;

	/** 15단계 대상 업체(승인·이용·영업 중, 출발지 지역, 이사 유형)에 알린다. */
	@EventListener
	void onPublished(QuoteRequestPublished event) {
		List<Long> companies = directoryService.findEligible(event.move().fromRegion(), event.moveType()).stream()
			.map(EligiblePartner::id).toList();
		directoryService.findManagers(companies).values().forEach(managerId -> notificationService.send(managerId,
			NotificationType.QUOTE_REQUEST_RECEIVED, "request:" + event.requestId(),
			NotificationTarget.partnerRequest(event.requestId()), NotificationText.move(event.move())));
	}

	/** 견적을 요청한 프로젝트 소유자에게 알린다. 업체를 고를 수 있는 사람이 소유자뿐이라 다른 참여자에게는 보내지 않는다. */
	@EventListener
	void onSubmitted(OfferSubmitted event) {
		toRequester(event.projectId(), NotificationType.OFFER_RECEIVED, "offer:" + event.offerId(),
			NotificationTarget.offer(event.projectId(), event.requestId(), event.offerId()),
			companyName(event.companyId()) + "의 견적 " + NotificationText.won(event.totalWon()));
	}

	/** 바꾼 쪽의 상대에게 알린다. 자동 만료처럼 바꾼 사람이 없으면 양쪽 모두에게 알린다. */
	@EventListener
	void onMatchChanged(MatchChanged event) {
		MatchNotice notice = MatchNotice.of(event);
		String key = "match-event:" + event.eventId();
		if (event.actor() != MatchSide.COMPANY) {
			toCompany(event.companyId(), notice.type(), key, NotificationTarget.partnerMatch(event.matchId()),
				notice.body(NotificationText.move(event.move())));
		}
		if (event.actor() != MatchSide.REQUESTER) {
			toRequester(event.projectId(), notice.type(), key, NotificationTarget.match(event.projectId(), event.matchId()),
				notice.body(companyName(event.companyId())));
		}
	}

	/** 업체의 관리 회원에게 알린다. 매칭 당사자에게는 휴업·이용 정지 중에도 남긴다. */
	private void toCompany(Long companyId, NotificationType type, String key, NotificationTarget target, String body) {
		directoryService.findManagers(List.of(companyId)).values()
			.forEach(managerId -> notificationService.send(managerId, type, key, target, body));
	}

	private void toRequester(Long projectId, NotificationType type, String key, NotificationTarget target, String body) {
		projectService.findOwnerId(projectId)
			.ifPresent(ownerId -> notificationService.send(ownerId, type, key, target, body));
	}

	private String companyName(Long companyId) {
		return directoryService.findNames(List.of(companyId)).getOrDefault(companyId, "업체");
	}
}
