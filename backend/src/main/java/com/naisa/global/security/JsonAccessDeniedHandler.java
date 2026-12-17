package com.naisa.global.security;

import java.io.IOException;

import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.InvalidCsrfTokenException;
import org.springframework.security.web.csrf.MissingCsrfTokenException;
import org.springframework.stereotype.Component;

import com.naisa.global.exception.ErrorCode;
import com.naisa.global.response.ApiResponse;
import com.naisa.domain.user.domain.UserRole;
import com.naisa.domain.user.service.UserService;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class JsonAccessDeniedHandler implements AccessDeniedHandler {

	private final ObjectMapper objectMapper;
	private final JsonAuthenticationEntryPoint authenticationEntryPoint;
	private final UserService userService;

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response,
		AccessDeniedException accessDeniedException) throws IOException, ServletException {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if ((accessDeniedException instanceof MissingCsrfTokenException
			|| accessDeniedException instanceof InvalidCsrfTokenException)
			&& (authentication == null || !authentication.isAuthenticated()
				|| authentication instanceof AnonymousAuthenticationToken)) {
			authenticationEntryPoint.commence(request, response,
				new InsufficientAuthenticationException("로그인이 필요합니다."));
			return;
		}
		ErrorCode code = deniedCode(request, authentication, accessDeniedException);
		response.setStatus(code.getStatus().value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding("UTF-8");
		objectMapper.writeValue(response.getWriter(), ApiResponse.fail(code.getCode(), code.getMessage()));
	}

	/** 가입 미완료가 먼저이고, 그다음 업체·관리자 경로의 역할 부족을 구분해 화면이 안내할 곳을 고를 수 있게 한다. */
	private ErrorCode deniedCode(HttpServletRequest request, Authentication authentication,
		AccessDeniedException exception) {
		String uri = request.getRequestURI();
		if (!(authentication != null && authentication.getPrincipal() instanceof NaisaOAuth2User user)
			|| exception instanceof MissingCsrfTokenException || exception instanceof InvalidCsrfTokenException
			|| !uri.startsWith("/api/")) {
			return ErrorCode.FORBIDDEN;
		}
		if (!userService.isSignupCompleted(user.userId())) return ErrorCode.SIGNUP_INCOMPLETE;
		if (uri.startsWith("/api/partner/")) {
			// PARTNER인데 막혔다면 업체가 이용 정지 상태다.
			return userService.findAccess(user.userId()).filter(access -> access.has(UserRole.PARTNER)).isPresent()
				? ErrorCode.PARTNER_SUSPENDED : ErrorCode.PARTNER_ROLE_REQUIRED;
		}
		if (uri.startsWith("/api/admin/")) return ErrorCode.ADMIN_ROLE_REQUIRED;
		return ErrorCode.FORBIDDEN;
	}
}
