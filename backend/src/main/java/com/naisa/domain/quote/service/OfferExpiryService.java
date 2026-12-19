package com.naisa.domain.quote.service;

import java.time.LocalDateTime;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.quote.repository.QuoteOfferRepository;

import lombok.RequiredArgsConstructor;

/**
 * 유효기간이 지난 견적을 1분마다 찾아 알린다. 견적 상태는 바꾸지 않는다(만료는 유효기간으로 계산한다).
 * 서버가 잠시 꺼져 있었어도 놓치지 않도록 지난 하루를 다시 본다.
 */
@Service
@RequiredArgsConstructor
public class OfferExpiryService {

	private static final int LOOKBACK_DAYS = 1;

	private final QuoteOfferRepository offerRepository;
	private final ApplicationEventPublisher events;

	@Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void announceExpired() {
		LocalDateTime now = QuoteRequestService.now();
		offerRepository.findExpired(now.minusDays(LOOKBACK_DAYS), now).forEach(events::publishEvent);
	}
}
