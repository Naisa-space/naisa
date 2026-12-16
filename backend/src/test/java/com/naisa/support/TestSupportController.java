package com.naisa.support;

import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.user.service.UserService;
import com.naisa.domain.user.service.TokenService;
import com.naisa.domain.user.service.TokenService.TokenPair;
import com.naisa.global.security.AuthCookieService;
import com.naisa.global.security.JwtTokenService;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** 카카오 로그인과 초대 없이 공동 편집을 시험할 수 있게 한다. 테스트 소스에만 있어 배포되지 않는다. */
@RestController
@Profile("test")
class TestSupportController {

	private final UserService userService;
	private final JdbcTemplate jdbcTemplate;
	private final JwtTokenService jwtTokenService;
	private final TokenService tokenService;
	private final AuthCookieService cookieService;

	TestSupportController(UserService userService, JdbcTemplate jdbcTemplate, JwtTokenService jwtTokenService,
		TokenService tokenService, AuthCookieService cookieService) {
		this.userService = userService;
		this.jdbcTemplate = jdbcTemplate;
		this.jwtTokenService = jwtTokenService;
		this.tokenService = tokenService;
		this.cookieService = cookieService;
	}

	@GetMapping("/test/login/{userId}")
	TestLoginResponse login(@PathVariable Long userId, HttpServletRequest request, HttpServletResponse response) {
		storeLogin(userId, request, true);
		TokenPair pair = tokenService.issue(userId);
		java.time.Duration maxAge = java.time.Duration.between(java.time.Instant.now(), pair.refreshExpiresAt());
		cookieService.writeRefresh(response, pair.refreshToken(), maxAge);
		return new TestLoginResponse(pair.accessToken(), pair.accessExpiresIn());
	}

	@GetMapping("/test/login-session-only/{userId}")
	void loginWithoutJwtDetails(@PathVariable Long userId, HttpServletRequest request) {
		storeLogin(userId, request, false);
	}

	private void storeLogin(Long userId, HttpServletRequest request, boolean attachJwtDetails) {
		List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_USER"));
		NaisaOAuth2User user = new NaisaOAuth2User(userId, userService.getUser(userId).getDisplayName(),
			Map.of("id", userId.toString()), authorities);
		OAuth2AuthenticationToken authentication = new OAuth2AuthenticationToken(user, authorities, "kakao");
		if (attachJwtDetails) {
			String accessToken = jwtTokenService.issueAccessToken(userId).value();
			authentication.setDetails(jwtTokenService.verifyAccessToken(accessToken));
		}
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		request.getSession(true)
			.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
	}

	/** 역할이 NONE이면 참여자에서 뺀다. */
	@GetMapping("/test/projects/{projectId}/members/{userId}/{role}")
	void changeMember(@PathVariable Long projectId, @PathVariable Long userId, @PathVariable String role) {
		jdbcTemplate.update("DELETE FROM project_member WHERE project_id = ? AND user_id = ?", projectId, userId);
		if (!"NONE".equals(role)) {
			jdbcTemplate.update("INSERT INTO project_member (project_id, user_id, role, joined_at) "
				+ "VALUES (?, ?, ?, CURRENT_TIMESTAMP)", projectId, userId, role);
		}
	}

	record TestLoginResponse(String accessToken, long expiresIn) {
	}
}
