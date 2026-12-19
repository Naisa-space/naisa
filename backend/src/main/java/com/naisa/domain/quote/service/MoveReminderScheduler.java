package com.naisa.domain.quote.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.naisa.domain.quote.repository.MovingMatchRepository;

/**
 * 이사 예정일 며칠 전(daysBefore) 정해진 시각부터 그날이 끝날 때까지 확정된 이사를 찾아 알린다.
 * 이사일이 한국 날짜이므로 시각도 한국 시간이다. 그날 안이면 늦게 확정됐거나 서버가 늦게 켜져도 보낸다.
 */
@Component
public class MoveReminderScheduler {

	private final MoveReminderService reminderService;
	private final MovingMatchRepository matchRepository;
	private final int daysBefore;
	private final LocalTime time;

	MoveReminderScheduler(MoveReminderService reminderService, MovingMatchRepository matchRepository,
		@Value("${naisa.quote.move-reminder.days-before}") int daysBefore,
		@Value("${naisa.quote.move-reminder.time}") String time) {
		if (daysBefore < 0) throw new IllegalArgumentException("이사 리마인드는 이사 당일이나 그 전이어야 합니다.");
		this.reminderService = reminderService;
		this.matchRepository = matchRepository;
		this.daysBefore = daysBefore;
		this.time = LocalTime.parse(time);
	}

	@Scheduled(fixedDelay = 300_000, initialDelay = 60_000)
	void run() {
		runAt(LocalDateTime.now(QuoteSchedule.KST));
	}

	/** 한국 시각 now에 보낼 리마인드를 처리한다. 이사마다 트랜잭션이 따로다. */
	public void runAt(LocalDateTime now) {
		if (now.toLocalTime().isBefore(time)) return;
		LocalDate moveDate = now.toLocalDate().plusDays(daysBefore);
		matchRepository.findConfirmedOn(moveDate).forEach(match -> reminderService.remind(match, moveDate));
	}
}
