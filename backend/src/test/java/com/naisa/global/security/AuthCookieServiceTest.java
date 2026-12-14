package com.naisa.global.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;

class AuthCookieServiceTest {

	@Test
	void forcesSecureHttpOnlyAndSameSiteInProductionConfiguration() {
		AuthCookieService service = new AuthCookieService(
			new JwtProperties("test-secret", Duration.ofDays(14), true, false));
		MockHttpServletResponse response = new MockHttpServletResponse();

		service.writeRefresh(response, "refresh", Duration.ofDays(14));

		String cookie = response.getHeader(HttpHeaders.SET_COOKIE);
		assertThat(cookie).contains("Secure", "HttpOnly", "SameSite=Lax", "Path=/api/auth");
	}

	@Test
	void permitsInsecureCookieOnlyWhenLocalConfigurationExplicitlyDisablesSecure() {
		AuthCookieService service = new AuthCookieService(
			new JwtProperties("test-secret", Duration.ofDays(14), false, true));
		MockHttpServletResponse response = new MockHttpServletResponse();

		service.writeRefresh(response, "refresh", Duration.ofDays(14));

		assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).doesNotContain("Secure");
	}
}
