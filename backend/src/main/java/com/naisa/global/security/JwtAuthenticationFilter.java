package com.naisa.global.security;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import com.naisa.domain.user.service.UserService;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private final JwtTokenService tokenService;
	private final JsonAuthenticationEntryPoint authenticationEntryPoint;
	private final UserService userService;

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return request.getRequestURI().startsWith("/api/auth/")
			|| HttpMethod.GET.matches(request.getMethod())
				&& request.getRequestURI().startsWith("/api/public/layout-shares/");
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
		throws ServletException, IOException {
		String token = bearerToken(request);
		if (token == null) token = webSocketToken(request);
		if (token == null) {
			var authentication = SecurityContextHolder.getContext().getAuthentication();
			if (authentication != null && authentication.getPrincipal() instanceof NaisaOAuth2User user
				&& userService.findAccess(user.userId()).isEmpty()) {
				SecurityContextHolder.clearContext();
				reject(request, response);
				return;
			}
			chain.doFilter(request, response);
			return;
		}
		if (token.isBlank()) {
			reject(request, response);
			return;
		}
		try {
			JwtTokenService.VerifiedToken verified = tokenService.verifyAccessToken(token);
			if (userService.findAccess(verified.userId()).isEmpty()) {
				SecurityContextHolder.clearContext();
				reject(request, response);
				return;
			}
			NaisaOAuth2User principal = new NaisaOAuth2User(verified.userId(), null, Map.of(),
				List.of(new SimpleGrantedAuthority("ROLE_USER")));
			UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
				principal, null, principal.getAuthorities());
			authentication.setDetails(verified);
			SecurityContext context = SecurityContextHolder.createEmptyContext();
			context.setAuthentication(authentication);
			SecurityContextHolder.setContext(context);
			chain.doFilter(request, response);
		}
		catch (JwtTokenService.InvalidJwtException exception) {
			SecurityContextHolder.clearContext();
			reject(request, response);
		}
	}

	private String bearerToken(HttpServletRequest request) {
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header == null) return null;
		if (!header.startsWith("Bearer ")) return "";
		return header.substring(7);
	}

	private String webSocketToken(HttpServletRequest request) {
		if (!"websocket".equalsIgnoreCase(request.getHeader(HttpHeaders.UPGRADE))) return null;
		String protocols = request.getHeader("Sec-WebSocket-Protocol");
		if (protocols == null) return null;
		for (String protocol : protocols.split(",")) {
			String value = protocol.trim();
			if (value.startsWith("naisa.jwt.")) return value.substring("naisa.jwt.".length());
		}
		return null;
	}

	private void reject(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
		authenticationEntryPoint.commence(request, response,
			new InsufficientAuthenticationException("유효한 Access Token이 필요합니다."));
	}
}
