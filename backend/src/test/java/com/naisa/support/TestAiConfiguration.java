package com.naisa.support;

import java.util.function.Consumer;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;

import com.naisa.domain.chat.integration.AiModelClient;

/** 실제 LLM 없이 브라우저 사용자 흐름을 검증할 때만 켜는 결정적 테스트 대역이다. */
@Configuration(proxyBeanMethods = false)
@Profile("test")
@ConditionalOnProperty(name = "naisa.test-ai.enabled", havingValue = "true")
class TestAiConfiguration {

	@Bean
	@Primary
	AiModelClient testAiModelClient() {
		return (request, onDelta) -> answer(onDelta);
	}

	private static AiModelClient.Answer answer(Consumer<String> onDelta) {
		onDelta.accept("최근 MIBT 취향과 현재 배치를 함께 확인했어요. ");
		onDelta.accept("동선을 비우고 가구 간격을 먼저 맞춰 보세요.");
		return new AiModelClient.Answer(
			"최근 MIBT 취향과 현재 배치를 함께 확인했어요. 동선을 비우고 가구 간격을 먼저 맞춰 보세요.",
			24, 18);
	}
}
