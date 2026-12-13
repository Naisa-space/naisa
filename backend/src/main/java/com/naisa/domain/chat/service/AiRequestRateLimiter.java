package com.naisa.domain.chat.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.naisa.domain.chat.integration.AiProperties;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

@Component
public class AiRequestRateLimiter {
	private final Map<Long, Deque<Instant>> requests = new ConcurrentHashMap<>();
	private final AiProperties properties;
	private final Clock clock;

	@Autowired
	public AiRequestRateLimiter(AiProperties properties) {
		this(properties, Clock.systemUTC());
	}

	AiRequestRateLimiter(AiProperties properties, Clock clock) {
		this.properties = properties;
		this.clock = clock;
	}

	public void acquire(Long userId) {
		Deque<Instant> timestamps = requests.computeIfAbsent(userId, ignored -> new ArrayDeque<>());
		synchronized (timestamps) {
			Instant cutoff = clock.instant().minus(1, ChronoUnit.MINUTES);
			while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) timestamps.removeFirst();
			if (timestamps.size() >= properties.getRequestsPerMinute()) {
				throw new BusinessException(ErrorCode.AI_RATE_LIMIT);
			}
			timestamps.addLast(clock.instant());
		}
	}
}
