package com.naisa.global.config;

import java.util.List;
import java.util.function.Predicate;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.naisa.global.security.JsonAccessDeniedHandler;
import com.naisa.global.security.JsonAuthenticationEntryPoint;
import com.naisa.global.security.JwtAuthenticationFilter;
import com.naisa.global.security.JwtProperties;
import com.naisa.global.security.OAuth2LoginFailureHandler;
import com.naisa.global.security.OAuth2LoginSuccessHandler;
import com.naisa.global.security.NaisaOAuth2UserService;
import com.naisa.global.security.NaisaOAuth2User;
import com.naisa.domain.partner.service.PartnerAccessService;
import com.naisa.domain.user.domain.UserAccess;
import com.naisa.domain.user.domain.UserRole;
import com.naisa.domain.user.service.UserService;

import lombok.RequiredArgsConstructor;

@Configuration
@RequiredArgsConstructor
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {

	private final JsonAuthenticationEntryPoint authenticationEntryPoint;
	private final JsonAccessDeniedHandler accessDeniedHandler;
	private final JwtAuthenticationFilter jwtAuthenticationFilter;
	private final OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler;
	private final OAuth2LoginFailureHandler oAuth2LoginFailureHandler;
	private final NaisaOAuth2UserService naisaOAuth2UserService;
	private final UserService userService;
	private final PartnerAccessService partnerAccessService;
	private final JwtProperties jwtProperties;

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		CookieCsrfTokenRepository csrfTokenRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
		csrfTokenRepository.setCookiePath("/");
		// 화면과 API가 다른 사이트면 CSRF 쿠키도 SameSite=None; Secure여야 요청에 실린다. 인증 쿠키와 같은 값을 쓴다.
		csrfTokenRepository.setCookieCustomizer(cookie -> cookie
			.sameSite(jwtProperties.cookieSameSite())
			.secure(jwtProperties.cookieSecure()));
		CsrfTokenRequestAttributeHandler csrfRequestHandler = new CsrfTokenRequestAttributeHandler();

		http
			.cors(Customizer.withDefaults())
			.csrf(csrf -> csrf
				.csrfTokenRepository(csrfTokenRepository)
				.csrfTokenRequestHandler(csrfRequestHandler))
			.formLogin(AbstractHttpConfigurer::disable)
			.httpBasic(AbstractHttpConfigurer::disable)
			.logout(AbstractHttpConfigurer::disable)
			.oauth2Login(oauth -> oauth
				.userInfoEndpoint(userInfo -> userInfo.userService(naisaOAuth2UserService))
				.successHandler(oAuth2LoginSuccessHandler)
				.failureHandler(oAuth2LoginFailureHandler))
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
			.exceptionHandling(exception -> exception
				.authenticationEntryPoint(authenticationEntryPoint)
				.accessDeniedHandler(accessDeniedHandler))
			.authorizeHttpRequests(auth -> auth
				.requestMatchers(HttpMethod.GET, "/mibt/images/**").permitAll()
				.requestMatchers(HttpMethod.GET, "/api/public/layout-shares/**").permitAll()
				// 방문 알림은 로그인 전에도 보낸다(#177). CSRF는 그대로 확인한다.
				.requestMatchers(HttpMethod.POST, "/api/visits").permitAll()
				// 문의는 로그인하지 않아도 보낸다(#181). 보낸 횟수는 서비스에서 제한한다.
				.requestMatchers(HttpMethod.POST, "/api/inquiries").permitAll()
				.requestMatchers(
					"/", "/error", "/favicon.ico",
					"/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**",
					"/oauth2/**", "/login/oauth2/**", "/api/auth/**")
				.permitAll()
				.requestMatchers(HttpMethod.GET, "/api/users/me").authenticated()
				.requestMatchers(HttpMethod.POST, "/api/users/me/signup").authenticated()
				// 서비스 역할은 토큰이 아니라 요청마다 DB의 현재 값으로 확인한다. 승인·정지가 바로 반영된다.
				.requestMatchers("/api/admin/**").access(requireAccess(access -> access.has(UserRole.ADMIN)))
				// 정지 사유를 볼 수 있게 내 업체 조회만 열어 두고, 나머지 업체 기능은 이용 중인 업체만 쓴다.
				.requestMatchers(HttpMethod.GET, "/api/partner/me").access(requireAccess(access -> access.has(UserRole.PARTNER)))
				.requestMatchers("/api/partner/**").access(requireOperablePartner())
				.requestMatchers("/api/**").access(requireAccess(UserAccess::signupCompleted))
			.anyRequest().permitAll())
			.addFilterBefore(jwtAuthenticationFilter, CsrfFilter.class);
		return http.build();
	}

	/** PARTNER 역할이고 업체가 승인·이용 중일 때만 허용한다. 정지 전에 발급된 토큰도 지금 상태로 판단한다. */
	private AuthorizationManager<RequestAuthorizationContext> requireOperablePartner() {
		AuthorizationManager<RequestAuthorizationContext> partner = requireAccess(access -> access.has(UserRole.PARTNER));
		return (authentication, context) -> {
			if (!partner.authorize(authentication, context).isGranted()) return new AuthorizationDecision(false);
			return new AuthorizationDecision(authentication.get().getPrincipal() instanceof NaisaOAuth2User user
				&& partnerAccessService.isOperable(user.userId()));
		};
	}

	/** 로그인 주체의 현재 가입 상태·역할이 조건을 만족할 때만 허용한다. 회원이 없으면 거부한다. */
	private AuthorizationManager<RequestAuthorizationContext> requireAccess(Predicate<UserAccess> rule) {
		return (authentication, context) -> {
			Object principal = authentication.get().getPrincipal();
			return new AuthorizationDecision(principal instanceof NaisaOAuth2User user
				&& userService.findAccess(user.userId()).filter(rule).isPresent());
		};
	}

	@Bean
	public CorsConfigurationSource corsConfigurationSource(
		@Value("${naisa.frontend-base-url}") String frontendBaseUrl) {
		CorsConfiguration configuration = new CorsConfiguration();
		configuration.setAllowedOrigins(List.of(frontendBaseUrl));
		configuration.setAllowedMethods(List.of(
			HttpMethod.GET.name(), HttpMethod.POST.name(), HttpMethod.PUT.name(), HttpMethod.PATCH.name(),
			HttpMethod.DELETE.name(), HttpMethod.OPTIONS.name()));
		configuration.setAllowedHeaders(List.of(
			HttpHeaders.CONTENT_TYPE, HttpHeaders.ACCEPT, HttpHeaders.AUTHORIZATION, "X-XSRF-TOKEN"));
		configuration.setAllowCredentials(true);
		configuration.setMaxAge(3600L);

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", configuration);
		return source;
	}
}
