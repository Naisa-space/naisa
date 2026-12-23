package com.naisa.domain.workspace.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.repository.ProjectDetails;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.user.service.UserService;
import com.naisa.domain.workspace.domain.EditOperation;
import com.naisa.domain.workspace.domain.WorkspaceDocument;
import com.naisa.domain.workspace.repository.EditEventRepository;
import com.naisa.domain.workspace.repository.WorkspaceDocumentRepository;
import com.naisa.domain.workspace.repository.WorkspaceDocumentRepository.StoredDocument;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/** 워크스페이스 배치의 조회와 편집. 권한은 매번 프로젝트에서 확인해 회수되면 바로 막는다. */
@Service
@RequiredArgsConstructor
public class WorkspaceDocumentService {

	/** 편집 내용은 최근 것만 남긴다. */
	private static final int KEPT_DELTAS = 1_000;
	/** 오래 끊겼던 화면이 다시 보낸 편집도 가려내도록 편집 ID는 더 오래 남긴다. */
	private static final int KEPT_EVENT_DAYS = 30;

	private final ProjectService projectService;
	private final UserService userService;
	private final WorkspaceDocumentRepository documentRepository;
	private final EditEventRepository eventRepository;
	private final VersionService versionService;
	private final ObjectMapper objectMapper;

	public ProjectRole requireAccess(Long projectId, Long userId) {
		requireActiveAccount(userId);
		return projectService.getProject(projectId, userId).role();
	}

	/** 문의 서비스가 문의 연결·관리자 권한을 확인한 후 사용하는 저장 문서 조회. 세션이나 멤버십을 만들지 않는다. */
	@Transactional(readOnly = true)
	public JsonNode readForInquiry(Long projectId) {
		if (!projectService.isActiveProject(projectId)) {
			throw new BusinessException(ErrorCode.PROJECT_NOT_FOUND);
		}
		return documentRepository.find(projectId).map(document -> WorkspaceDocument.parse(document.pages()).pages())
			.orElseGet(() -> WorkspaceDocument.create().pages());
	}

	@Transactional
	public Snapshot open(Long projectId, Long userId) {
		requireActiveAccount(userId);
		ProjectDetails project = projectService.getProject(projectId, userId);
		StoredDocument document = documentRepository.find(projectId).orElseGet(() -> {
			documentRepository.insertIfAbsent(projectId, WorkspaceDocument.create().toJson(), now());
			return load(projectId);
		});
		return new Snapshot(document.seq(), WorkspaceDocument.parse(document.pages()).pages(), project.role(),
			project.name());
	}

	/** 화면이 보낸 이름은 믿지 않고 저장된 이름과 역할을 읽는다. 열 권한이 없으면 예외가 난다. */
	@Transactional(readOnly = true)
	public ProjectDetails findProject(Long projectId, Long userId) {
		requireActiveAccount(userId);
		return projectService.getProject(projectId, userId);
	}

	/** @return 반영한 순번. 이미 반영한 편집이면 {@code applied}가 false다. */
	@Transactional
	public EditResult edit(Long projectId, Long userId, String commandId, List<EditOperation> operations) {
		// 먼저 잠가야 이후 조회가 앞선 편집까지 반영된 값을 읽는다.
		StoredDocument stored = load(projectId);
		if (requireAccess(projectId, userId) == ProjectRole.VIEWER) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "보기 권한으로는 편집할 수 없습니다.");
		}
		if (eventRepository.exists(projectId, commandId)) {
			return new EditResult(stored.seq(), false);
		}
		versionService.recordBeforeEdit(projectId, userId, stored);
		WorkspaceDocument document = WorkspaceDocument.parse(stored.pages());
		document.apply(operations);

		long seq = stored.seq() + 1;
		LocalDateTime now = now();
		documentRepository.update(projectId, seq, document.toJson(), now);
		eventRepository.insert(projectId, seq, commandId, userId, objectMapper.writeValueAsString(operations), now);
		if (seq > KEPT_DELTAS) {
			eventRepository.clearDelta(projectId, seq - KEPT_DELTAS);
		}
		return new EditResult(seq, true);
	}

	@Scheduled(cron = "0 0 4 * * *")
	public void deleteOldEvents() {
		eventRepository.deleteBefore(now().minusDays(KEPT_EVENT_DAYS));
	}

	/** 저장하는 시각은 모두 UTC다. */
	private static LocalDateTime now() {
		return LocalDateTime.now(ZoneOffset.UTC);
	}

	private StoredDocument load(Long projectId) {
		return documentRepository.findForUpdate(projectId)
			.orElseThrow(() -> new BusinessException(ErrorCode.PROJECT_NOT_FOUND));
	}

	private void requireActiveAccount(Long userId) {
		if (userService.findAccess(userId).isEmpty()) throw new BusinessException(ErrorCode.UNAUTHORIZED);
	}

	public record Snapshot(long seq, JsonNode pages, ProjectRole role, String name) {
	}

	public record EditResult(long seq, boolean applied) {
	}
}
