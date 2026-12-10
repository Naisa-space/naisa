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
		ErrorCode code = authentication != null && authentication.getPrincipal() instanceof NaisaOAuth2User user
			&& !(accessDeniedException instanceof MissingCsrfTokenException)
			&& !(accessDeniedException instanceof InvalidCsrfTokenException)
			&& !userService.isSignupCompleted(user.userId())
			&& request.getRequestURI().startsWith("/api/")
			? ErrorCode.SIGNUP_INCOMPLETE : ErrorCode.FORBIDDEN;
		response.setStatus(code.getStatus().value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding("UTF-8");
		objectMapper.writeValue(response.getWriter(), ApiResponse.fail(code.getCode(), code.getMessage()));
	}
}
