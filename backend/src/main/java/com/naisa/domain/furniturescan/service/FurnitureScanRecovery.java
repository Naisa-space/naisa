package com.naisa.domain.furniturescan.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.naisa.domain.furniturescan.integration.FurnitureScanProperties;
import com.naisa.domain.furniturescan.repository.FurnitureScanRepository;

/**
 * 끝나지 못한 작업을 실패로 정리한다. 작업은 메모리의 실행기에만 있어 서버가 다시 시작하면 사라진다.
 * 그대로 두면 화면은 영원히 "분석 중"을 본다. 원본 사진을 남기지 않으므로 이어서 하지 않고 다시 올리게 한다.
 */
@Component
public class FurnitureScanRecovery {

	static final String MESSAGE = "분석이 끝나지 않았어요. 사진을 다시 올려 주세요.";
	private static final Logger log = LoggerFactory.getLogger(FurnitureScanRecovery.class);

	private final FurnitureScanRepository repository;
	private final FurnitureScanProperties properties;
	private final Clock clock;

	@Autowired
	public FurnitureScanRecovery(FurnitureScanRepository repository, FurnitureScanProperties properties) {
		this(repository, properties, Clock.systemUTC());
	}

	FurnitureScanRecovery(FurnitureScanRepository repository, FurnitureScanProperties properties, Clock clock) {
		this.repository = repository;
		this.properties = properties;
		this.clock = clock;
	}

	/** 켜질 때는 이 서버가 맡았던 작업이 모두 사라졌으므로, 켜기 전에 시작한 작업을 모두 정리한다. */
	@EventListener(ApplicationReadyEvent.class)
	public void onStartup() {
		LocalDateTime now = LocalDateTime.now(clock);
		report(repository.failStale(now, MESSAGE, now), "startup");
	}

	@Scheduled(fixedDelayString = "${naisa.furniture-scan.cleanup-interval:PT1M}")
	public void cleanUp() {
		LocalDateTime now = LocalDateTime.now(clock);
		report(repository.failStale(now.minus(properties.getStaleAfter()), MESSAGE, now), "scheduled");
	}

	private static void report(int count, String reason) {
		if (count > 0) log.warn("furniture scan: failed {} stale job(s) ({})", count, reason);
	}
}
