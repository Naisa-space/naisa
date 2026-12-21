package com.naisa.domain.floorplanscan.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.naisa.domain.floorplanscan.integration.FloorPlanScanProperties;
import com.naisa.domain.floorplanscan.repository.FloorPlanScanRepository;

/** 끝나지 못한 작업을 실패로 정리한다. 원본 이미지를 남기지 않으므로 이어서 하지 않고 다시 요청하게 한다. */
@Component
public class FloorPlanScanRecovery {

	static final String MESSAGE = "인식이 끝나지 않았어요. 다시 시도해 주세요.";
	private static final Logger log = LoggerFactory.getLogger(FloorPlanScanRecovery.class);

	private final FloorPlanScanRepository repository;
	private final FloorPlanScanProperties properties;
	private final Clock clock;

	@Autowired
	public FloorPlanScanRecovery(FloorPlanScanRepository repository, FloorPlanScanProperties properties) {
		this(repository, properties, Clock.systemUTC());
	}

	FloorPlanScanRecovery(FloorPlanScanRepository repository, FloorPlanScanProperties properties, Clock clock) {
		this.repository = repository;
		this.properties = properties;
		this.clock = clock;
	}

	@EventListener(ApplicationReadyEvent.class)
	public void onStartup() {
		LocalDateTime now = LocalDateTime.now(clock);
		report(repository.failStale(now, MESSAGE, now), "startup");
	}

	@Scheduled(fixedDelayString = "${naisa.floor-plan-scan.cleanup-interval:PT1M}")
	public void cleanUp() {
		LocalDateTime now = LocalDateTime.now(clock);
		report(repository.failStale(now.minus(properties.getStaleAfter()), MESSAGE, now), "scheduled");
	}

	private static void report(int count, String reason) {
		if (count > 0) log.warn("floor plan scan: failed {} stale job(s) ({})", count, reason);
	}
}
