package com.naisa.domain.floorplanscan.service;

import java.util.concurrent.ThreadPoolExecutor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import com.naisa.domain.floorplanscan.integration.FloorPlanScanProperties;

/**
 * 평면도 인식 전용 실행기. 사진 가구 분석과 나눈 이유: 도면은 수십 초 걸릴 수 있어 같은 줄에 서면 가구 분석이 밀린다.
 * 넘치면 기다리게 하지 않고 바로 거절한다(AbortPolicy).
 */
@Configuration
public class FloorPlanScanExecutorConfig {

	public static final String EXECUTOR = "floorPlanScanExecutor";

	@Bean(name = EXECUTOR)
	public ThreadPoolTaskExecutor floorPlanScanExecutor(FloorPlanScanProperties properties) {
		ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
		executor.setCorePoolSize(properties.getConcurrency());
		executor.setMaxPoolSize(properties.getConcurrency());
		executor.setQueueCapacity(properties.getQueueCapacity());
		executor.setThreadNamePrefix("floor-plan-scan-");
		executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
		// 끄는 중에는 기다리지 않는다. 끝나지 못한 작업은 다시 켤 때 정리된다(FloorPlanScanRecovery).
		executor.setWaitForTasksToCompleteOnShutdown(false);
		return executor;
	}
}
