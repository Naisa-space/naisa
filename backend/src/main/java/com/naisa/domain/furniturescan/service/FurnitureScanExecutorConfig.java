package com.naisa.domain.furniturescan.service;

import java.util.concurrent.ThreadPoolExecutor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import com.naisa.domain.furniturescan.integration.FurnitureScanProperties;

/**
 * 사진 분석 전용 실행기. AI 호출은 수 초씩 걸려 요청 스레드에서 기다리면 톰캣 스레드가 묶인다.
 * 동시 호출 수와 대기열을 정해 두고, 넘치면 기다리게 하지 않고 바로 거절한다(AbortPolicy).
 */
@Configuration
public class FurnitureScanExecutorConfig {

	public static final String EXECUTOR = "furnitureScanExecutor";

	@Bean(name = EXECUTOR)
	public ThreadPoolTaskExecutor furnitureScanExecutor(FurnitureScanProperties properties) {
		ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
		executor.setCorePoolSize(properties.getConcurrency());
		executor.setMaxPoolSize(properties.getConcurrency());
		executor.setQueueCapacity(properties.getQueueCapacity());
		executor.setThreadNamePrefix("furniture-scan-");
		executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
		// 끄는 중에는 기다리지 않는다. 끝나지 못한 작업은 다시 켤 때 정리된다(FurnitureScanRecovery).
		executor.setWaitForTasksToCompleteOnShutdown(false);
		return executor;
	}
}
