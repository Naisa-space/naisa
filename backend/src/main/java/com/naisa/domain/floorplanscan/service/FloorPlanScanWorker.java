package com.naisa.domain.floorplanscan.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.floorplanscan.domain.PlanLayout;
import com.naisa.domain.floorplanscan.domain.PlanLayout.InvalidLayoutException;
import com.naisa.domain.floorplanscan.integration.FloorPlanScanProperties;
import com.naisa.domain.floorplanscan.integration.FloorPlanVisionClient;
import com.naisa.domain.floorplanscan.integration.FloorPlanVisionClient.TransientVisionException;
import com.naisa.domain.floorplanscan.repository.FloorPlanScanRepository;
import com.naisa.global.exception.BusinessException;

/**
 * 작업 하나를 처리한다. 실행기 스레드에서 돈다.
 * 모양이 틀린 답과 일시 오류만 정해진 횟수만큼 다시 묻는다. 값이 조금 벗어난 답은 PlanLayout이 고쳐 쓰므로 다시 묻지 않는다.
 */
@Component
public class FloorPlanScanWorker {

	private static final Logger log = LoggerFactory.getLogger(FloorPlanScanWorker.class);

	private final FloorPlanScanRepository repository;
	private final FloorPlanVisionClient client;
	private final FloorPlanScanProperties properties;
	private final ObjectMapper objectMapper;
	private final Clock clock;

	@Autowired
	public FloorPlanScanWorker(FloorPlanScanRepository repository, FloorPlanVisionClient client,
		FloorPlanScanProperties properties, ObjectMapper objectMapper) {
		this(repository, client, properties, objectMapper, Clock.systemUTC());
	}

	FloorPlanScanWorker(FloorPlanScanRepository repository, FloorPlanVisionClient client,
		FloorPlanScanProperties properties, ObjectMapper objectMapper, Clock clock) {
		this.repository = repository;
		this.client = client;
		this.properties = properties;
		this.objectMapper = objectMapper;
		this.clock = clock;
	}

	public void run(Long scanId, byte[] jpeg, String hint) {
		if (repository.start(scanId, now()) == 0) return;
		long started = System.nanoTime();
		int inputTokens = 0;
		int outputTokens = 0;
		String lastError = "평면도를 인식하지 못했어요. 다시 시도하거나 직접 그려 주세요.";
		for (int attempt = 1; attempt <= properties.getMaxAttempts(); attempt++) {
			if (repository.recordAttempt(scanId, attempt, now()) == 0) return;
			try {
				FloorPlanVisionClient.Result result = client.describe(jpeg, hint);
				inputTokens += result.inputTokens();
				outputTokens += result.outputTokens();
				PlanLayout layout = PlanLayout.read(result.output());
				int latency = elapsed(started);
				repository.complete(scanId, objectMapper.writeValueAsString(layout.toJson(objectMapper)), attempt,
					inputTokens, outputTokens, latency, now());
				log.info("floor plan scan {} done: attempt={}, rooms={}, tokens={}/{}, {}ms", scanId, attempt,
					layout.rooms().size(), inputTokens, outputTokens, latency);
				return;
			} catch (InvalidLayoutException | TransientVisionException exception) {
				log.warn("floor plan scan {} attempt {} failed: {}", scanId, attempt, exception.getMessage());
				lastError = exception instanceof InvalidLayoutException
					? "평면도에서 방을 읽지 못했어요. 다른 이미지로 시도하거나 직접 그려 주세요."
					: "AI 응답이 늦어요. 잠시 후 다시 시도해 주세요.";
				if (attempt < properties.getMaxAttempts() && !backoff(attempt)) break;
			} catch (BusinessException exception) {
				lastError = exception.getMessage();
				break;
			} catch (RuntimeException exception) {
				log.error("floor plan scan {} failed", scanId, exception);
				break;
			}
		}
		repository.failAfterCalls(scanId, lastError.length() > 200 ? lastError.substring(0, 200) : lastError,
			inputTokens, outputTokens, elapsed(started), now());
	}

	private boolean backoff(int attempt) {
		try {
			Thread.sleep(properties.getRetryBackoff().toMillis() << (attempt - 1));
			return true;
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	private static int elapsed(long started) {
		return (int) ((System.nanoTime() - started) / 1_000_000);
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}
}
