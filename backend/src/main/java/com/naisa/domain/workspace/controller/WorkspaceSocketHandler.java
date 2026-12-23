package com.naisa.domain.workspace.controller;

import java.io.IOException;
import java.time.Clock;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Stream;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.SubProtocolCapable;
import org.springframework.web.socket.adapter.NativeWebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.member.domain.MemberAccessChanged;
import com.naisa.domain.user.domain.AccountWithdrawn;
import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.repository.ProjectDetails;
import com.naisa.domain.workspace.domain.EditOperation;
import com.naisa.domain.workspace.domain.InvalidEditException;
import com.naisa.domain.workspace.service.WorkspaceDocumentService;
import com.naisa.domain.workspace.service.WorkspaceDocumentService.EditResult;
import com.naisa.domain.workspace.service.WorkspaceDocumentService.Snapshot;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import jakarta.websocket.Session;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 같은 워크스페이스를 연 사람들에게 편집과 접속자를 전달한다. 메시지 형식은 docs/07_API_SPEC.md에 있다.
 * 접속자를 메모리에 두므로 서버는 한 대로 실행해야 한다. 로그아웃하거나 로그인이 만료되면 톰캣이 연결을 닫는다(1008).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkspaceSocketHandler extends TextWebSocketHandler implements SubProtocolCapable {

	static final CloseStatus ACCESS_LOST = new CloseStatus(4403, "access lost");
	private static final int MAX_OPERATIONS = 2_000;
	/** 화면은 20초마다 신호를 보낸다. 세 번 놓치면 끊긴 것으로 본다. */
	private static final long IDLE_TIMEOUT_MS = 60_000;
	private static final long ACCESS_CHECK_MS = 20_000;

	private final WorkspaceDocumentService documentService;
	private final ObjectMapper objectMapper;
	private final Clock clock;

	/** 프로젝트별 연결. 저장과 전달 순서가 같도록 프로젝트의 잠금 안에서만 바꾸고 읽는다. */
	private final Map<Long, Map<String, WorkspaceConnection>> rooms = new ConcurrentHashMap<>();
	/** 방마다 마지막으로 보낸 이름(init 포함). 바뀌지 않은 이름은 다시 보내지 않는다. 방 잠금 안에서만 쓴다. */
	private final Map<Long, String> names = new ConcurrentHashMap<>();
	/** 이름 조회부터 전송까지를 프로젝트별로 한 줄로 세운다. 방 잠금과 따로 둬 편집이 조회를 기다리지 않는다. */
	private final List<Lock> renameLocks = Stream.generate(() -> (Lock) new ReentrantLock()).limit(64).toList();
	private final List<Lock> locks = Stream.generate(() -> (Lock) new ReentrantLock()).limit(64).toList();

	@Override
	public void afterConnectionEstablished(WebSocketSession session) {
		if (session instanceof NativeWebSocketSession wrapper) {
			wrapper.getNativeSession(Session.class).setMaxIdleTimeout(IDLE_TIMEOUT_MS);
		}
		Visitor visitor = visitorOf(session);
		if (!visitor.accessExpiresAt().isAfter(clock.instant())) {
			closeQuietly(session, ACCESS_LOST);
			return;
		}
		inRoom(visitor.projectId(), () -> {
			// 잠금을 기다리는 동안 만료됐으면 이름과 배치를 보내지 않는다.
			if (!visitor.accessExpiresAt().isAfter(clock.instant())) {
				closeQuietly(session, ACCESS_LOST);
				return;
			}
			Snapshot snapshot;
			try {
				snapshot = documentService.open(visitor.projectId(), visitor.userId());
			}
			catch (BusinessException exception) {
				closeQuietly(session, ACCESS_LOST);
				return;
			}
			// 문서를 읽는 동안 만료됐을 수도 있다.
			if (!visitor.accessExpiresAt().isAfter(clock.instant())) {
				closeQuietly(session, ACCESS_LOST);
				return;
			}
			names.put(visitor.projectId(), snapshot.name());
			WorkspaceConnection connection = new WorkspaceConnection(session, visitor, snapshot.role());
			rooms.computeIfAbsent(visitor.projectId(), id -> new LinkedHashMap<>())
				.put(connection.id(), connection);
			connection.send(message(new Init(connection.id(), snapshot.seq(), snapshot.role(), snapshot.pages(),
				snapshot.name())));
			sendParticipants(visitor.projectId());
		});
	}

	@Override
	public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
		Long projectId = visitorOf(session).projectId();
		inRoom(projectId, () -> {
			Map<String, WorkspaceConnection> room = rooms.get(projectId);
			WorkspaceConnection connection = room == null ? null : room.remove(session.getId());
			if (connection == null) {
				return;
			}
			connection.stop();
			if (room.isEmpty()) {
				rooms.remove(projectId);
				names.remove(projectId);
			}
			else {
				sendParticipants(projectId);
			}
		});
	}

	@Override
	protected void handleTextMessage(WebSocketSession session, TextMessage message) {
		if (!visitorOf(session).accessExpiresAt().isAfter(clock.instant())) {
			close(session, ACCESS_LOST);
			return;
		}
		Request request;
		try {
			request = objectMapper.readValue(message.getPayload(), Request.class);
		}
		catch (JacksonException exception) {
			close(session, CloseStatus.BAD_DATA);
			return;
		}
		Visitor visitor = visitorOf(session);
		if (request.type() == RequestType.renamed) {
			renamed(session, visitor);
			return;
		}
		inRoom(visitor.projectId(), () -> {
			if (!visitor.accessExpiresAt().isAfter(clock.instant())) {
				close(session, ACCESS_LOST);
				return;
			}
			Map<String, WorkspaceConnection> room = rooms.get(visitor.projectId());
			WorkspaceConnection connection = room == null ? null : room.get(session.getId());
			if (connection == null) {
				return;
			}
			switch (request.type()) {
				case edit -> edit(connection, request, room.values());
				case look -> look(connection, request);
				case renamed -> {
					// 잠금 밖에서 처리한다.
				}
				case ping -> connection.send(message(new Pong()));
			}
		});
	}

	private void edit(WorkspaceConnection sender, Request request, Collection<WorkspaceConnection> everyone) {
		Visitor visitor = sender.visitor();
		UUID eventId = request.eventId();
		try {
			if (request.operations() == null || request.operations().isEmpty()
				|| request.operations().size() > MAX_OPERATIONS) {
				throw new InvalidEditException("한 번에 보낼 수 있는 편집 개수가 아닙니다.");
			}
			List<EditOperation> operations = request.operations();
			EditResult result = documentService.edit(visitor.projectId(), visitor.userId(),
				eventId.toString(), operations);
			if (!result.applied()) {
				sender.send(message(new Ack(eventId)));
				return;
			}
			TextMessage edit = message(new Edit(result.seq(), eventId, operations));
			everyone.forEach(connection -> connection.send(edit));
		}
		catch (InvalidEditException exception) {
			sender.send(message(new Reject(eventId, exception.getMessage())));
		}
		catch (BusinessException exception) {
			// 보기 권한으로 바뀌었으면 다시 연결해 새 권한을 받고, 권한이 없어졌으면 연결할 수 없다.
			sender.close(ACCESS_LOST);
		}
		catch (RuntimeException exception) {
			// 화면이 편집을 보관했다가 다시 연결한 뒤 보낸다.
			log.error("워크스페이스 편집을 저장하지 못했습니다. projectId={}", visitor.projectId(), exception);
			sender.close(CloseStatus.SERVER_ERROR);
		}
	}

	/**
	 * 이름은 프로젝트 수정 API로 바꾸고, 바꾼 화면이 성공한 뒤 이것을 보낸다. 다른 사람 화면에 바로 반영하려고
	 * 저장된 이름을 읽어 모두에게 알린다. 화면이 보낸 이름은 받지 않아 저장되지 않은 이름이 퍼지지 않는다.
	 *
	 * <p>이름은 소유자만 바꿀 수 있어 소유자의 알림만 처리한다. 프로젝트 조회는 방 잠금 밖에서 해, 같은 잠금을 쓰는
	 * 다른 프로젝트의 편집이 이 조회를 기다리지 않게 한다.
	 */
	private void renamed(WebSocketSession session, Visitor visitor) {
		Long projectId = visitor.projectId();
		// 저장은 알림보다 먼저 끝나므로, 알림을 차례로 처리하면 마지막 알림이 마지막으로 저장된 이름을 읽는다.
		Lock order = renameLocks.get(Math.floorMod(projectId.hashCode(), renameLocks.size()));
		order.lock();
		try {
			ProjectDetails project;
			try {
				project = documentService.findProject(projectId, visitor.userId());
			}
			catch (BusinessException exception) {
				close(session, ACCESS_LOST);
				return;
			}
			if (project.role() != ProjectRole.OWNER) {
				return;
			}
			inRoom(projectId, () -> {
				Map<String, WorkspaceConnection> room = rooms.get(projectId);
				if (room == null || !room.containsKey(session.getId())) {
					return;
				}
				if (!visitor.accessExpiresAt().isAfter(clock.instant())) {
					close(session, ACCESS_LOST);
					return;
				}
				if (project.name().equals(names.get(projectId))) {
					return;
				}
				names.put(projectId, project.name());
				TextMessage notice = message(new Project(project.name()));
				room.values().forEach(connection -> connection.send(notice));
			});
		}
		finally {
			order.unlock();
		}
	}

	private void look(WorkspaceConnection connection, Request request) {
		String pageId = request.pageId();
		if (pageId == null || pageId.length() > 64 || pageId.equals(connection.pageId())) {
			return;
		}
		connection.look(pageId);
		sendParticipants(connection.visitor().projectId());
	}

	/**
	 * 편집하지 않는 사람도 권한이 바뀌면 여기서 끊는다. 권한이 남아 있으면 다시 연결해 새 역할을 받는다.
	 * 참여자 화면에서 바꾼 권한은 {@link #onAccessChanged}가 바로 반영하고, 이것은 그 밖의 경로를 위한 것이다.
	 */
	@Scheduled(fixedDelay = ACCESS_CHECK_MS, initialDelay = ACCESS_CHECK_MS)
	void checkAccess() {
		rooms.keySet().forEach(this::checkAccess);
	}

	/** 저장이 끝난 뒤에 확인해야 바뀐 권한을 읽는다. */
	@TransactionalEventListener(fallbackExecution = true)
	void onAccessChanged(MemberAccessChanged event) {
		checkAccess(event.projectId());
	}

	/** Immediately stop every tab of a withdrawn account, including idle viewers. */
	@TransactionalEventListener
	void onAccountWithdrawn(AccountWithdrawn event) {
		rooms.keySet().forEach(projectId -> inRoom(projectId, () ->
			rooms.getOrDefault(projectId, Map.of()).values().stream()
				.filter(connection -> connection.visitor().userId().equals(event.userId())).toList()
				.forEach(connection -> connection.close(ACCESS_LOST))));
	}

	private void checkAccess(Long projectId) {
		inRoom(projectId, () -> rooms.getOrDefault(projectId, Map.of()).values().stream()
			.filter(connection -> !hasSameRole(connection))
			.toList()
			.forEach(connection -> connection.close(ACCESS_LOST)));
	}

	private boolean hasSameRole(WorkspaceConnection connection) {
		Visitor visitor = connection.visitor();
		try {
			return visitor.accessExpiresAt().isAfter(clock.instant())
				&& documentService.requireAccess(visitor.projectId(), visitor.userId()) == connection.role();
		}
		catch (BusinessException exception) {
			return false;
		}
	}

	@Override
	public List<String> getSubProtocols() {
		return List.of("naisa");
	}

	private void sendParticipants(Long projectId) {
		Collection<WorkspaceConnection> everyone = rooms.get(projectId).values();
		TextMessage participants = message(new Participants(everyone.stream()
			.map(connection -> new Participant(connection.id(), connection.visitor().userId(),
				connection.visitor().displayName(), connection.pageId()))
			.toList()));
		everyone.forEach(connection -> connection.send(participants));
	}

	private void inRoom(Long projectId, Runnable action) {
		Lock lock = roomLock(projectId);
		lock.lock();
		try {
			action.run();
		}
		finally {
			lock.unlock();
		}
	}

	Lock roomLock(Long projectId) {
		return locks.get(Math.floorMod(projectId.hashCode(), locks.size()));
	}

	private TextMessage message(Object body) {
		return new TextMessage(objectMapper.writeValueAsString(body));
	}

	private static Visitor visitorOf(WebSocketSession session) {
		return (Visitor) session.getAttributes().get(WorkspaceHandshakeInterceptor.VISITOR);
	}

	/**
	 * 방에 들어온 연결이면 그 연결의 전송 스레드가 닫게 한다. 보내던 메시지와 닫기가 겹치지 않아 상태 코드가 그대로 간다.
	 * 아직 방에 없는 세션은 보낼 것도 없어 바로 닫는다.
	 */
	private void close(WebSocketSession session, CloseStatus status) {
		Long projectId = visitorOf(session).projectId();
		inRoom(projectId, () -> {
			Map<String, WorkspaceConnection> room = rooms.get(projectId);
			WorkspaceConnection connection = room == null ? null : room.get(session.getId());
			if (connection != null) {
				connection.close(status);
			}
			else {
				closeQuietly(session, status);
			}
		});
	}

	private static void closeQuietly(WebSocketSession session, CloseStatus status) {
		try {
			session.close(status);
		}
		catch (IOException ignored) {
			// 이미 끊긴 연결이다.
		}
	}

	enum RequestType {
		edit, look, ping, renamed
	}

	record Request(RequestType type, UUID eventId, List<EditOperation> operations, String pageId) {

		Request {
			if (type == null || (type == RequestType.edit && eventId == null)) {
				throw new InvalidEditException("메시지 형식이 올바르지 않습니다.");
			}
		}
	}

	record Init(String type, String connectionId, long seq, ProjectRole role, Object pages, String name) {

		Init(String connectionId, long seq, ProjectRole role, Object pages, String name) {
			this("init", connectionId, seq, role, pages, name);
		}
	}

	/** 워크스페이스(프로젝트) 정보가 바뀌었다. 지금은 이름만 알린다. */
	record Project(String type, String name) {

		Project(String name) {
			this("project", name);
		}
	}

	record Edit(String type, long seq, UUID eventId, List<EditOperation> operations) {

		Edit(long seq, UUID eventId, List<EditOperation> operations) {
			this("edit", seq, eventId, operations);
		}
	}

	record Ack(String type, UUID eventId) {

		Ack(UUID eventId) {
			this("ack", eventId);
		}
	}

	record Reject(String type, UUID eventId, String message) {

		Reject(UUID eventId, String message) {
			this("reject", eventId, message);
		}
	}

	record Participants(String type, List<Participant> participants) {

		Participants(List<Participant> participants) {
			this("participants", participants);
		}
	}

	record Participant(String connectionId, Long userId, String displayName, String pageId) {
	}

	record Pong(String type) {

		Pong() {
			this("pong");
		}
	}
}
