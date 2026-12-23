package com.naisa.domain.workspace.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import com.naisa.domain.project.domain.ProjectRole;

class WorkspaceConnectionTest {

	private final WebSocketSession session = mock(WebSocketSession.class);

	private WorkspaceConnection connection() {
		when(session.getId()).thenReturn("s1");
		Visitor visitor = new Visitor(1L, 2L, "참여자", Instant.now().plusSeconds(180));
		return new WorkspaceConnection(session, visitor, ProjectRole.EDITOR);
	}

	@Test
	void closesOnlyAfterTheMessageBeingSentFinishes() throws Exception {
		CountDownLatch sending = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		AtomicBoolean closedWhileSending = new AtomicBoolean();
		AtomicBoolean inSend = new AtomicBoolean();
		doAnswer(invocation -> {
			inSend.set(true);
			sending.countDown();
			release.await(5, TimeUnit.SECONDS);
			inSend.set(false);
			return null;
		}).when(session).sendMessage(any());
		doAnswer(invocation -> {
			closedWhileSending.set(inSend.get());
			return null;
		}).when(session).close(any());
		WorkspaceConnection connection = connection();

		connection.send(new TextMessage("participants"));
		assertThat(sending.await(5, TimeUnit.SECONDS)).isTrue();
		connection.close(WorkspaceSocketHandler.ACCESS_LOST);
		Thread.sleep(100);
		verify(session, never()).close(any());

		release.countDown();
		verify(session, timeout(5_000)).close(WorkspaceSocketHandler.ACCESS_LOST);
		assertThat(closedWhileSending).isFalse();
	}

	@Test
	void dropsWaitingMessagesAndKeepsTheFirstCloseStatus() throws Exception {
		CountDownLatch sending = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		doAnswer(invocation -> {
			sending.countDown();
			release.await(5, TimeUnit.SECONDS);
			return null;
		}).when(session).sendMessage(any());
		WorkspaceConnection connection = connection();

		connection.send(new TextMessage("first"));
		assertThat(sending.await(5, TimeUnit.SECONDS)).isTrue();
		connection.send(new TextMessage("second"));
		connection.close(WorkspaceSocketHandler.ACCESS_LOST);
		connection.close(CloseStatus.SERVER_ERROR);
		connection.send(new TextMessage("after close"));
		release.countDown();

		verify(session, timeout(5_000)).close(WorkspaceSocketHandler.ACCESS_LOST);
		verify(session, never()).close(CloseStatus.SERVER_ERROR);
		verify(session, timeout(1_000).times(1)).sendMessage(any());
	}
}
