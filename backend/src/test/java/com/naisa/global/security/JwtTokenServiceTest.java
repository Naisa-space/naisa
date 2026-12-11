package com.naisa.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

class JwtTokenServiceTest {

	@Test
	void accessTokenExpiresExactlyAfterThreeMinutes() {
		MutableClock clock = new MutableClock(Instant.parse("2026-12-11T00:00:00Z"));
		JwtTokenService service = new JwtTokenService(properties(), clock);
		JwtTokenService.IssuedToken token = service.issueAccessToken(7L);
		assertThat(token.expiresAt()).isEqualTo(clock.instant().plusSeconds(180));
		assertThat(service.verifyAccessToken(token.value()).userId()).isEqualTo(7L);
		clock.advance(Duration.ofMinutes(3));
		assertThatThrownBy(() -> service.verifyAccessToken(token.value()))
			.isInstanceOf(JwtTokenService.InvalidJwtException.class);
	}

	@Test
	void rejectsRefreshTokenAtAccessBoundary() {
		JwtTokenService service = new JwtTokenService(properties());
		String refresh = service.issueRefreshToken(1L).value();
		assertThatThrownBy(() -> service.verifyAccessToken(refresh))
			.isInstanceOf(JwtTokenService.InvalidJwtException.class);
	}

	private JwtProperties properties() {
		return new JwtProperties("test-secret-must-be-at-least-32-bytes-long", Duration.ofDays(14), false);
	}

	private static final class MutableClock extends Clock {
		private Instant instant;
		private MutableClock(Instant instant) { this.instant = instant; }
		void advance(Duration duration) { instant = instant.plus(duration); }
		@Override public ZoneId getZone() { return ZoneId.of("UTC"); }
		@Override public Clock withZone(ZoneId zone) { return this; }
		@Override public Instant instant() { return instant; }
	}
}
