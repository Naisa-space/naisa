package com.naisa.domain.workspace.controller;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import com.naisa.domain.user.service.UserService;
import com.naisa.domain.workspace.service.WorkspaceDocumentService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.security.JwtTokenService;
import com.naisa.global.security.NaisaOAuth2User;

import lombok.RequiredArgsConstructor;

/** 연결하기 전에 프로젝트 권한을 확인하고 연결에 사용자를 붙인다. */
@Component
@RequiredArgsConstructor
public class WorkspaceHandshakeInterceptor implements HandshakeInterceptor {

	static final String VISITOR = "visitor";
	private static final Pattern PATH = Pattern.compile("/api/workspaces/(\\d{1,18})/socket");

	private final WorkspaceDocumentService documentService;
	private final UserService userService;
	private final JwtTokenService tokenService;

	@Override
	public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
		Map<String, Object> attributes) {
		Matcher path = PATH.matcher(request.getURI().getPath());
		if (!path.matches()) {
			response.setStatusCode(HttpStatus.NOT_FOUND);
			return false;
		}
		JwtTokenService.VerifiedToken token = accessToken(request);
		if (token == null && request.getPrincipal() instanceof Authentication authentication
			&& authentication.getPrincipal() instanceof NaisaOAuth2User sessionUser) {
			token = new JwtTokenService.VerifiedToken(sessionUser.userId(), java.time.Instant.MAX);
		}
		if (token == null) {
			response.setStatusCode(HttpStatus.UNAUTHORIZED);
			return false;
		}
		Long projectId = Long.valueOf(path.group(1));
		try {
			documentService.requireAccess(projectId, token.userId());
		}
		catch (BusinessException exception) {
			response.setStatusCode(exception.getErrorCode().getStatus());
			return false;
		}
		attributes.put(VISITOR, new Visitor(projectId, token.userId(),
			userService.getUser(token.userId()).getDisplayName(), token.expiresAt()));
		return true;
	}

	private JwtTokenService.VerifiedToken accessToken(ServerHttpRequest request) {
		String protocols = request.getHeaders().getFirst("Sec-WebSocket-Protocol");
		if (protocols == null) return null;
		for (String protocol : protocols.split(",")) {
			String value = protocol.trim();
			if (!value.startsWith("naisa.jwt.")) continue;
			try {
				return tokenService.verifyAccessToken(value.substring("naisa.jwt.".length()));
			}
			catch (JwtTokenService.InvalidJwtException exception) {
				return null;
			}
		}
		return null;
	}

	@Override
	public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
		Exception exception) {
	}
}
