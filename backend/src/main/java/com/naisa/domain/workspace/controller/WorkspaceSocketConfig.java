package com.naisa.domain.workspace.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WorkspaceSocketConfig implements WebSocketConfigurer {

	private final WorkspaceSocketHandler handler;
	private final WorkspaceHandshakeInterceptor handshakeInterceptor;
	private final String frontendBaseUrl;

	public WorkspaceSocketConfig(WorkspaceSocketHandler handler, WorkspaceHandshakeInterceptor handshakeInterceptor,
		@Value("${naisa.frontend-base-url}") String frontendBaseUrl) {
		this.handler = handler;
		this.handshakeInterceptor = handshakeInterceptor;
		this.frontendBaseUrl = frontendBaseUrl;
	}

	/** 로그인과 가입 완료는 SecurityConfig의 {@code /api/**} 규칙이 확인한다. */
	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		registry.addHandler(handler, "/api/workspaces/*/socket")
			.addInterceptors(handshakeInterceptor)
			.setAllowedOrigins(frontendBaseUrl);
	}
}
