package com.naisa.support;

import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.user.service.UserService;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.servlet.http.HttpServletRequest;

/** 카카오를 거치지 않고 실제 로그인 세션을 만든다. 테스트 소스에만 있어 배포되지 않는다. */
@RestController
@Profile("test")
class TestLoginController {

	private final UserService userService;

	TestLoginController(UserService userService) {
		this.userService = userService;
	}

	@GetMapping("/test/login/{userId}")
	void login(@PathVariable Long userId, HttpServletRequest request) {
		List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_USER"));
		NaisaOAuth2User user = new NaisaOAuth2User(userId, userService.getUser(userId).getDisplayName(),
			Map.of("id", userId.toString()), authorities);
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(new OAuth2AuthenticationToken(user, authorities, "kakao"));
		request.getSession(true)
			.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
	}
}
