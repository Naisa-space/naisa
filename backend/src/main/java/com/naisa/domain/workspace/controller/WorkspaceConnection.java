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
 *
 * <p>세션에 쓰는 일(보내기·닫기)은 전송 스레드 하나만 한다. 보내는 중에 다른 스레드가 닫으면
 * 닫는 코드가 깨져 화면이 권한 회수(4403)를 알아채지 못한다(#175).
 */
class WorkspaceConnection {

	private static final int MAX_WAITING = 512;
	/** 큐에 넣는 닫기 신호. 내용이 아니라 같은 객체인지로 알아본다. */
	private static final TextMessage CLOSE = new TextMessage("close");

	private final WebSocketSession session;
	private final Visitor visitor;
	private final ProjectRole role;
	private final BlockingQueue<TextMessage> waiting = new ArrayBlockingQueue<>(MAX_WAITING);
	private final Thread sender;
	private volatile String pageId;
	private volatile boolean closing;
	private volatile CloseStatus closeStatus;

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
		if (!closing && !waiting.offer(message)) {
			close(CloseStatus.SESSION_NOT_RELIABLE);
		}
	}

	/**
	 * 부른 뒤로는 밀려 있던 메시지도 보내지 않는다. 지금 보내는 메시지가 있으면 그걸 마친 뒤 전송 스레드가 닫는다.
	 * 부른 쪽은 기다리지 않아 다른 편집을 막지 않는다. 처음 부른 상태 코드로 닫는다.
	 */
	void close(CloseStatus status) {
		synchronized (this) {
			if (closing) {
				return;
			}
			closeStatus = status;
			closing = true;
		}
		waiting.clear();
		while (!waiting.offer(CLOSE)) {
			waiting.poll();
		}
	}

	void stop() {
		sender.interrupt();
	}

	private void sendWaiting() {
		try {
			while (true) {
				TextMessage message = waiting.take();
				if (message == CLOSE) {
					closeSession(closeStatus);
					return;
				}
				if (!closing) {
					session.sendMessage(message);
				}
			}
		}
		catch (InterruptedException stopped) {
			Thread.currentThread().interrupt();
		}
		catch (IOException | IllegalStateException disconnected) {
			closing = true;
			closeSession(CloseStatus.SERVER_ERROR);
		}
	}

	private void closeSession(CloseStatus status) {
		try {
			session.close(status);
		}
		catch (IOException | IllegalStateException ignored) {
			// 이미 끊긴 연결이다.
		}
	}
}
