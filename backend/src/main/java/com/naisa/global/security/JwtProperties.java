package com.naisa.global.security;

import java.time.Duration;
import java.util.Locale;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

/**
 * 인증 설정.
 * cookieSameSite는 화면과 API가 다른 사이트일 때(예: Vercel 화면 + EC2 API) {@code None}으로 둔다.
 * {@code None}은 브라우저가 Secure 쿠키에만 허용하므로 cookieSecure도 켜야 한다.
 */
@ConfigurationProperties("naisa.auth")
public record JwtProperties(String jwtSecret, Duration refreshTokenTtl, boolean cookieSecure,
	boolean allowEphemeralSecret, String cookieSameSite) {

	public static final Duration ACCESS_TOKEN_TTL = Duration.ofMinutes(3);

	@ConstructorBinding
	public JwtProperties {
		refreshTokenTtl = refreshTokenTtl == null ? Duration.ofDays(14) : refreshTokenTtl;
		if (refreshTokenTtl.isNegative() || refreshTokenTtl.isZero()) {
			throw new IllegalArgumentException("Refresh Token 유효 시간은 양수여야 합니다.");
		}
		cookieSameSite = normalizeSameSite(cookieSameSite);
		if ("None".equals(cookieSameSite) && !cookieSecure) {
			throw new IllegalArgumentException("SameSite=None 쿠키는 Secure여야 합니다. AUTH_COOKIE_SECURE=true로 두세요.");
		}
	}

	public JwtProperties(String jwtSecret, Duration refreshTokenTtl, boolean cookieSecure, boolean allowEphemeralSecret) {
		this(jwtSecret, refreshTokenTtl, cookieSecure, allowEphemeralSecret, null);
	}

	private static String normalizeSameSite(String value) {
		if (value == null || value.isBlank()) return "Lax";
		return switch (value.trim().toLowerCase(Locale.ROOT)) {
			case "lax" -> "Lax";
			case "strict" -> "Strict";
			case "none" -> "None";
			default -> throw new IllegalArgumentException("쿠키 SameSite는 Lax, Strict, None 중 하나여야 합니다: " + value);
		};
	}
}
