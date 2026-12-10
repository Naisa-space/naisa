package com.naisa.domain.workspace.controller;

import java.io.IOException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import com.naisa.domain.project.domain.ProjectRole;

/**
 * 연결 하나. 보낼 메시지를 따로 쌓아 두어 느린 사람이 다른 사람의 편집을 막지 않는다.
 * 너무 많이 밀리면 연결을 끊는다. 화면은 다시 연결하면서 최신 상태를 받는다.
 */
class WorkspaceConnection {

	private static final int MAX_WAITING = 512;

	private final WebSocketSession session;
	private final Visitor visitor;
	private final ProjectRole role;
	private final BlockingQueue<TextMessage> waiting = new ArrayBlockingQueue<>(MAX_WAITING);
	private final Thread sender;
	private volatile String pageId;

	WorkspaceConnection(WebSocketSession session, Visitor visitor, ProjectRole role) {
		this.session = session;
		this.visitor = visitor;
		this.role = role;
		this.sender = Thread.ofVirtual().name("workspace-" + session.getId()).start(this::sendWaiting);
	}

	String id() {
		return session.getId();
	}

	Visitor visitor() {
		return visitor;
	}

	/** 연결할 때 화면에 알려 준 역할 */
	ProjectRole role() {
		return role;
	}

	String pageId() {
		return pageId;
	}

	void look(String pageId) {
		this.pageId = pageId;
	}

	void send(TextMessage message) {
		if (!waiting.offer(message)) {
			close(CloseStatus.SESSION_NOT_RELIABLE);
		}
	}

	void close(CloseStatus status) {
		// 닫는 동안 다른 편집이 기다리지 않도록 따로 실행한다.
		Thread.startVirtualThread(() -> {
			try {
				session.close(status);
			}
			catch (IOException ignored) {
				// 이미 끊긴 연결이다.
			}
		});
	}

	void stop() {
		sender.interrupt();
	}

	private void sendWaiting() {
		try {
			while (true) {
				session.sendMessage(waiting.take());
			}
		}
		catch (InterruptedException stopped) {
			Thread.currentThread().interrupt();
		}
		catch (IOException | IllegalStateException disconnected) {
			close(CloseStatus.SERVER_ERROR);
		}
	}
}
