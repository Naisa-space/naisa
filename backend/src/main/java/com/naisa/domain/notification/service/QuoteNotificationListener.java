package com.naisa.domain.notification.service;

import java.util.List;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.naisa.domain.notification.domain.NotificationTarget;
import com.naisa.domain.notification.domain.NotificationType;
import com.naisa.domain.partner.repository.PartnerDirectoryRepository.EligiblePartner;
import com.naisa.domain.partner.service.PartnerDirectoryService;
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

	/** 15단계 대상 업체(승인·이용·영업 중, 출발지 지역, 이사 유형)에 알린다. */
	@EventListener
	void onPublished(QuoteRequestPublished event) {
		List<Long> companies = directoryService.findEligible(event.move().fromRegion(), event.moveType()).stream()
			.map(EligiblePartner::id).toList();
		directoryService.findManagers(companies).values().forEach(managerId -> notificationService.send(managerId,
			NotificationType.QUOTE_REQUEST_RECEIVED, "request:" + event.requestId(),
			NotificationTarget.partnerRequest(event.requestId()), NotificationText.move(event.move())));
	}
}
