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
	void returnsTheExpirationPrecisionStoredInTheJwt() {
		MutableClock clock = new MutableClock(Instant.parse("2026-12-11T00:00:00.900Z"));
		JwtTokenService service = new JwtTokenService(properties(), clock);

		JwtTokenService.IssuedToken issued = service.issueAccessToken(7L);

		assertThat(issued.expiresAt()).isEqualTo(Instant.parse("2026-12-11T00:03:00Z"));
		assertThat(service.verifyAccessToken(issued.value()).expiresAt()).isEqualTo(issued.expiresAt());
		clock.advance(Duration.ofSeconds(120).minusMillis(900));
		assertThat(service.remainingSeconds(service.verifyAccessToken(issued.value()))).isEqualTo(60);
	}

	@Test
	void configuredSecretSurvivesRestartAndChangingItInvalidatesOldTokens() {
		String token = new JwtTokenService(properties()).issueRefreshToken(1L).value();

		assertThat(new JwtTokenService(properties()).verifyRefreshToken(token).userId()).isEqualTo(1L);
		JwtProperties changed = new JwtProperties("another-test-secret-at-least-32-bytes-long", Duration.ofDays(14),
			false, false);
		assertThatThrownBy(() -> new JwtTokenService(changed).verifyRefreshToken(token))
			.isInstanceOf(JwtTokenService.InvalidJwtException.class);
	}

	@Test
	void refusesToStartWithoutASecretOutsideExplicitDevelopmentMode() {
		JwtProperties missing = new JwtProperties("", Duration.ofDays(14), false, false);

		assertThatThrownBy(() -> new JwtTokenService(missing))
			.isInstanceOf(IllegalStateException.class);
	}

	@Test
	void rejectsRefreshTokenAtAccessBoundary() {
		JwtTokenService service = new JwtTokenService(properties());
		String refresh = service.issueRefreshToken(1L).value();
		assertThatThrownBy(() -> service.verifyAccessToken(refresh))
			.isInstanceOf(JwtTokenService.InvalidJwtException.class);
	}

	private JwtProperties properties() {
		return new JwtProperties("test-secret-must-be-at-least-32-bytes-long", Duration.ofDays(14), false, false);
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
