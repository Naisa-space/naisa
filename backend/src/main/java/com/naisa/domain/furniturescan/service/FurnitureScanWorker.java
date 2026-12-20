package com.naisa.domain.furniturescan.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.furniturescan.domain.FurnitureSpec;
import com.naisa.domain.furniturescan.domain.FurnitureSpec.InvalidSpecException;
import com.naisa.domain.furniturescan.integration.FurnitureScanProperties;
import com.naisa.domain.furniturescan.integration.FurnitureVisionClient;
import com.naisa.domain.furniturescan.integration.FurnitureVisionClient.TransientVisionException;
import com.naisa.domain.furniturescan.repository.FurnitureScanRepository;
import com.naisa.global.exception.BusinessException;

/**
 * 작업 하나를 처리한다. 실행기 스레드에서 돈다.
 * 형식 오류와 일시 오류는 정해진 횟수만큼 다시 묻고, 그 밖의 오류는 바로 실패로 남긴다.
 */
@Component
public class FurnitureScanWorker {

	private static final Logger log = LoggerFactory.getLogger(FurnitureScanWorker.class);

	private final FurnitureScanRepository repository;
	private final FurnitureVisionClient client;
	private final FurnitureScanProperties properties;
	private final ObjectMapper objectMapper;
	private final Clock clock;

	@Autowired
	public FurnitureScanWorker(FurnitureScanRepository repository, FurnitureVisionClient client,
		FurnitureScanProperties properties, ObjectMapper objectMapper) {
		this(repository, client, properties, objectMapper, Clock.systemUTC());
	}

	FurnitureScanWorker(FurnitureScanRepository repository, FurnitureVisionClient client,
		FurnitureScanProperties properties, ObjectMapper objectMapper, Clock clock) {
		this.repository = repository;
		this.client = client;
		this.properties = properties;
		this.objectMapper = objectMapper;
		this.clock = clock;
	}

	public void run(Long scanId, byte[] jpeg) {
		// 정리된 작업이면 하지 않는다.
		if (repository.start(scanId, now()) == 0) return;
		long started = System.nanoTime();
		int inputTokens = 0;
		int outputTokens = 0;
		String lastError = "사진을 분석하지 못했어요. 다시 시도해 주세요.";
		for (int attempt = 1; attempt <= properties.getMaxAttempts(); attempt++) {
			// 기다리는 사이 정리됐으면 AI를 더 부르지 않는다.
			if (repository.recordAttempt(scanId, attempt, now()) == 0) return;
			try {
				FurnitureVisionClient.Result result = client.describe(jpeg);
				inputTokens += result.inputTokens();
				outputTokens += result.outputTokens();
				FurnitureSpec spec = FurnitureSpec.read(result.output());
				int latency = (int) ((System.nanoTime() - started) / 1_000_000);
				repository.complete(scanId, objectMapper.writeValueAsString(spec.toJson(objectMapper)), attempt,
					inputTokens, outputTokens, latency, now());
				log.info("furniture scan {} done: attempt={}, tokens={}/{}, {}ms", scanId, attempt, inputTokens,
					outputTokens, latency);
				return;
			} catch (InvalidSpecException | TransientVisionException exception) {
				log.warn("furniture scan {} attempt {} failed: {}", scanId, attempt, exception.getMessage());
				lastError = exception instanceof InvalidSpecException
					? "사진에서 가구를 읽지 못했어요. 가구가 잘 보이게 다시 찍어 주세요."
					: "AI 응답이 늦어요. 잠시 후 다시 시도해 주세요.";
				if (attempt < properties.getMaxAttempts() && !backoff(attempt)) break;
			} catch (BusinessException exception) {
				lastError = exception.getMessage();
				break;
			} catch (RuntimeException exception) {
				log.error("furniture scan {} failed", scanId, exception);
				break;
			}
		}
		int latency = (int) ((System.nanoTime() - started) / 1_000_000);
		repository.failAfterCalls(scanId, lastError.length() > 200 ? lastError.substring(0, 200) : lastError,
			inputTokens, outputTokens, latency, now());
	}

	/** 다시 묻기 전에 기다린다. 횟수마다 두 배로 늘린다. 끊기면 false다. */
	private boolean backoff(int attempt) {
		try {
			Thread.sleep(properties.getRetryBackoff().toMillis() << (attempt - 1));
			return true;
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}
}
