package com.naisa.global.security;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class AuthCookieService {

	public static final String REFRESH_COOKIE = "NAISA_REFRESH";
	public static final String ACCESS_HANDOFF_COOKIE = "NAISA_ACCESS_HANDOFF";
	private final JwtProperties properties;

	public void writeRefresh(HttpServletResponse response, String token, Duration maxAge) {
		write(response, REFRESH_COOKIE, token, "/api/auth", maxAge);
	}

	public void writeAccessHandoff(HttpServletResponse response, String token) {
		write(response, ACCESS_HANDOFF_COOKIE, token, "/api/auth/exchange", JwtProperties.ACCESS_TOKEN_TTL);
	}

	public void clearRefresh(HttpServletResponse response) { write(response, REFRESH_COOKIE, "", "/api/auth", Duration.ZERO); }
	public void clearAccessHandoff(HttpServletResponse response) { write(response, ACCESS_HANDOFF_COOKIE, "", "/api/auth/exchange", Duration.ZERO); }
	public void clearSession(HttpServletResponse response) { write(response, "JSESSIONID", "", "/", Duration.ZERO); }

	public String read(HttpServletRequest request, String name) {
		if (request.getCookies() == null) return null;
		for (Cookie cookie : request.getCookies()) if (name.equals(cookie.getName())) return cookie.getValue();
		return null;
	}

	private void write(HttpServletResponse response, String name, String value, String path, Duration maxAge) {
		response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(name, value)
			.httpOnly(true).secure(properties.cookieSecure()).sameSite(properties.cookieSameSite()).path(path).maxAge(maxAge).build().toString());
	}
}
