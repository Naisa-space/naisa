package com.naisa.domain.workspace.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.JsonNode;

import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.workspace.domain.LayoutVersion;
import com.naisa.domain.workspace.domain.WorkspaceDocument;
import com.naisa.domain.workspace.repository.LayoutVersionRepository;
import com.naisa.domain.workspace.repository.LayoutVersionRepository.NewVersion;
import com.naisa.domain.workspace.repository.WorkspaceDocumentRepository;
import com.naisa.domain.workspace.repository.WorkspaceDocumentRepository.StoredDocument;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 워크스페이스 버전 기록. 버전은 화면이 보낸 페이지가 아니라 서버가 가진 그 시점의 배치를 고정한다.
 * 자동 버전은 최근 것만 남기고, 이름을 붙인 버전은 지우지 않는다.
 */
@Service
@RequiredArgsConstructor
public class VersionService {

	/** 남기는 자동 버전 수 */
	static final int KEPT_AUTO = 30;
	/** 이름 붙인 버전 상한. 버전 하나가 수 MB일 수 있어 끝없이 쌓이지 않게 한다. */
	static final int MAX_NAMED = 100;
	/** 마지막 버전에서 이만큼 지난 뒤 처음 편집하면 편집 전 상태를 자동 버전으로 남긴다. */
	static final Duration AUTO_INTERVAL = Duration.ofMinutes(30);

	private final ProjectService projectService;
	private final WorkspaceDocumentRepository documentRepository;
	private final LayoutVersionRepository versionRepository;

	/** 최근 버전부터. 참여자 누구나 본다. */
	public List<LayoutVersion> getVersions(Long projectId, Long userId) {
		projectService.getProject(projectId, userId);
		return versionRepository.findAll(projectId);
	}

	public VersionPages getVersion(Long projectId, Long versionId, Long userId) {
		projectService.getProject(projectId, userId);
		LayoutVersion version = versionRepository.find(projectId, versionId)
			.orElseThrow(() -> new BusinessException(ErrorCode.VERSION_NOT_FOUND));
		String pages = versionRepository.findPages(projectId, versionId)
			.orElseThrow(() -> new BusinessException(ErrorCode.VERSION_NOT_FOUND));
		return new VersionPages(version, WorkspaceDocument.parse(pages).pages());
	}

	/**
	 * 지금 배치를 버전으로 남긴다. 편집자와 소유자만 쓴다.
	 * 이름이 없으면 자동 버전이고, 마지막 버전 뒤로 바뀐 것이 없으면 새로 만들지 않고 마지막 버전을 돌려준다.
	 * 권한을 먼저 확인한 뒤에 문서를 잠근다. MySQL 기본(REPEATABLE READ)이면 잠금을 기다린 뒤에도
	 * 첫 조회 때의 스냅샷으로 마지막 번호를 읽어, 동시에 저장한 두 요청이 같은 번호를 넣는다.
	 * 그래서 커밋된 최신 값을 읽도록 READ COMMITTED로 연다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public LayoutVersion save(Long projectId, Long userId, String name) {
		ProjectRole role = projectService.getProject(projectId, userId).role();
		if (role == ProjectRole.VIEWER) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "보기 권한으로는 버전을 저장할 수 없습니다.");
		}
		String title = normalize(name);
		StoredDocument document = lockDocument(projectId);
		if (title == null) {
			LayoutVersion latest = versionRepository.findLatest(projectId).orElse(null);
			if (latest != null && latest.throughSeq() == document.seq()) {
				return latest;
			}
		} else if (versionRepository.countNamed(projectId) >= MAX_NAMED) {
			throw new BusinessException(ErrorCode.VERSION_LIMIT,
				"이름 붙인 버전은 " + MAX_NAMED + "개까지 저장할 수 있습니다.");
		}
		Long id = insert(projectId, userId, title, document);
		return versionRepository.find(projectId, id).orElseThrow();
	}

	/**
	 * 편집을 반영하기 전에 부른다. 부르는 쪽이 workspace_document 행을 이미 잠갔다.
	 * 마지막 버전 뒤로 바뀐 것이 있고 {@link #AUTO_INTERVAL}이 지났으면 편집 전 상태를 자동 버전으로 남긴다.
	 */
	void recordBeforeEdit(Long projectId, Long userId, StoredDocument document) {
		if (document.seq() == 0) {
			return;
		}
		LayoutVersion latest = versionRepository.findLatest(projectId).orElse(null);
		if (latest != null && (latest.throughSeq() == document.seq()
			|| latest.createdAt().isAfter(now().minus(AUTO_INTERVAL)))) {
			return;
		}
		insert(projectId, userId, null, document);
	}

	private Long insert(Long projectId, Long userId, String name, StoredDocument document) {
		int pageCount = WorkspaceDocument.parse(document.pages()).pages().size();
		NewVersion row = new NewVersion(projectId, versionRepository.findLastNo(projectId) + 1, name,
			document.seq(), userId, pageCount, document.pages(), now());
		versionRepository.insert(row);
		if (name == null) {
			versionRepository.findAutoNoAt(projectId, KEPT_AUTO - 1)
				.ifPresent(oldest -> versionRepository.deleteAutoBefore(projectId, oldest));
		}
		return row.id;
	}

	/** 아직 연 적이 없는 워크스페이스도 빈 페이지 하나로 시작한다. */
	private StoredDocument lockDocument(Long projectId) {
		return documentRepository.findForUpdate(projectId).orElseGet(() -> {
			documentRepository.insertIfAbsent(projectId, WorkspaceDocument.create().toJson(), now());
			return documentRepository.findForUpdate(projectId)
				.orElseThrow(() -> new BusinessException(ErrorCode.PROJECT_NOT_FOUND));
		});
	}

	/** 앞뒤 공백을 지우고, 비었으면 자동 버전으로 본다. */
	private static String normalize(String name) {
		if (name == null || name.isBlank()) {
			return null;
		}
		String title = name.strip();
		if (title.codePointCount(0, title.length()) > LayoutVersion.NAME_MAX) {
			throw new BusinessException(ErrorCode.INVALID_INPUT,
				"버전 이름은 " + LayoutVersion.NAME_MAX + "자 이하로 입력해 주세요.");
		}
		return title;
	}

	private static LocalDateTime now() {
		return LocalDateTime.now(ZoneOffset.UTC);
	}

	public record VersionPages(LayoutVersion version, JsonNode pages) {
	}
}
