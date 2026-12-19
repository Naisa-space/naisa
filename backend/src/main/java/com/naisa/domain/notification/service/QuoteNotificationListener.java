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
import com.naisa.domain.quote.domain.MoveReminderDue;
import com.naisa.domain.quote.domain.OfferExpired;
import com.naisa.domain.quote.domain.OfferSubmitted;
import com.naisa.domain.quote.domain.QuoteRequestClosed;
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

	/** 모집 마감은 업체를 고를 요청자에게 알린다. */
	@EventListener
	void onClosed(QuoteRequestClosed event) {
		toRequester(event.projectId(), NotificationType.QUOTE_REQUEST_CLOSED, "request:" + event.requestId(),
			NotificationTarget.request(event.projectId(), event.requestId()),
			NotificationText.move(event.move()) + " · 받은 견적을 확인해 주세요.");
	}

	/** 개별 견적의 만료는 낸 업체와 받은 요청자에게 알린다. 유효기간마다 한 번이다. */
	@EventListener
	void onExpired(OfferExpired event) {
		String key = "offer:" + event.offerId() + ":until:" + event.validUntil();
		toCompany(event.companyId(), NotificationType.OFFER_EXPIRED, key, NotificationTarget.partnerOffer(event.offerId()),
			NotificationText.move(event.move()) + " · 모집 중이면 견적을 고쳐 다시 제안할 수 있어요.");
		toRequester(event.projectId(), NotificationType.OFFER_EXPIRED, key,
			NotificationTarget.offer(event.projectId(), event.requestId(), event.offerId()),
			companyName(event.companyId()) + "의 견적은 더 선택할 수 없어요.");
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

	/** 확정된 이사의 양쪽 당사자에게 알린다. 이사일마다 한 번이다. */
	@EventListener
	void onReminder(MoveReminderDue event) {
		String key = "match:" + event.matchId() + ":move:" + event.move().moveDate();
		String move = NotificationText.move(event.move());
		toCompany(event.companyId(), NotificationType.MOVE_REMINDER, key, NotificationTarget.partnerMatch(event.matchId()),
			move + " 예정이에요.");
		toRequester(event.projectId(), NotificationType.MOVE_REMINDER, key,
			NotificationTarget.match(event.projectId(), event.matchId()),
			companyName(event.companyId()) + "와 함께하는 " + move + " 예정이에요.");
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
