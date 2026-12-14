package com.naisa.global.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("naisa.auth")
public record JwtProperties(String jwtSecret, Duration refreshTokenTtl, boolean cookieSecure,
	boolean allowEphemeralSecret) {

	public static final Duration ACCESS_TOKEN_TTL = Duration.ofMinutes(3);

	public JwtProperties {
		refreshTokenTtl = refreshTokenTtl == null ? Duration.ofDays(14) : refreshTokenTtl;
		if (refreshTokenTtl.isNegative() || refreshTokenTtl.isZero()) {
			throw new IllegalArgumentException("Refresh Token 유효 시간은 양수여야 합니다.");
		}
	}
}
