package com.naisa.domain.chat.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.naisa.domain.chat.integration.AiProperties;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

class AiRequestRateLimiterTest {
	@Test
	void rejectsBeforeProviderCallWhenMinuteLimitIsExceeded() {
		AiProperties properties = new AiProperties();
		properties.setRequestsPerMinute(2);
		AiRequestRateLimiter limiter = new AiRequestRateLimiter(properties,
			Clock.fixed(Instant.parse("2026-12-13T00:00:00Z"), ZoneOffset.UTC));
		limiter.acquire(1L);
		limiter.acquire(1L);
		assertThatThrownBy(() -> limiter.acquire(1L))
			.isInstanceOf(BusinessException.class)
			.extracting(exception -> ((BusinessException) exception).getErrorCode())
			.isEqualTo(ErrorCode.AI_RATE_LIMIT);
	}
}
