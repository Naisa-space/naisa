package com.naisa.domain.project.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.List;
import java.util.Optional;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.project.domain.MoveProject;
import com.naisa.domain.project.repository.MoveProjectRepository;
import com.naisa.domain.project.repository.ProjectDetails;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProjectService {

	private final MoveProjectRepository moveProjectRepository;
	private final ProjectCreationExecutor projectCreationExecutor;

	/** Serialize withdrawal with quote publishing, selection and project deletion. */
	@Transactional
	public void lockOwnedForWithdrawal(Long userId) {
		moveProjectRepository.lockOwnedForWithdrawal(userId);
	}

	@Transactional(readOnly = true)
	public ProjectPage getProjects(Long userId, int page, int size) {
		long totalElements = moveProjectRepository.countAccessibleProjects(userId);
		long offset = (long) page * size;
		List<ProjectDetails> projects = offset >= totalElements
			? List.of()
			: moveProjectRepository.findAccessibleProjects(userId, size, offset);
		long totalPages = totalElements == 0 ? 0 : (totalElements + size - 1) / size;
		return new ProjectPage(projects, page, size, totalElements, totalPages);
	}

	@Transactional(readOnly = true)
	public ProjectDetails getProject(Long projectId, Long userId) {
		return requireAccessible(projectId, userId);
	}

	/** 공개 토큰 검증처럼 회원 권한과 무관하게 프로젝트가 활성 상태인지 확인한다. */
	@Transactional(readOnly = true)
	public boolean isActiveProject(Long projectId) {
		return moveProjectRepository.findProject(projectId).isPresent();
	}

	/** 활성 프로젝트의 소유자. 삭제됐으면 비어 있다. 소유자에게 알릴 때처럼 회원 권한과 무관한 곳에서 쓴다. */
	@Transactional(readOnly = true)
	public Optional<Long> findOwnerId(Long projectId) {
		return moveProjectRepository.findProject(projectId).map(ProjectDetails::ownerId);
	}

	/** 공유 링크 발급처럼 프로젝트별 직렬화가 필요한 작업에서 활성 프로젝트 행을 잠근다. */
	@Transactional
	public void lockActiveProject(Long projectId) {
		moveProjectRepository.lockActiveProject(projectId)
			.orElseThrow(() -> new BusinessException(ErrorCode.PROJECT_NOT_FOUND));
	}

	/** 프로젝트 행을 먼저 잠근 뒤 OWNER 권한을 확인한다. 공유 관리와 삭제가 같은 잠금 순서를 사용한다. */
	@Transactional
	public ProjectDetails lockOwnedActiveProject(Long projectId, Long userId) {
		lockActiveProject(projectId);
		return requireOwner(projectId, userId);
	}

	@Transactional
	public ProjectDetails updateProject(Long projectId, Long userId, String name, LocalDate moveDate, String address) {
		ProjectDetails project = requireOwner(projectId, userId);
		int count = moveProjectRepository.updateOwnedProject(projectId, userId,
			MoveProject.normalizeName(name), MoveProject.validateMoveDate(moveDate), MoveProject.normalizeAddress(address),
			LocalDateTime.now(ZoneOffset.UTC));
		if (count != 1) {
			throw new BusinessException(ErrorCode.PROJECT_NOT_FOUND);
		}
		return findAccessible(project.id(), userId);
	}

	void deleteLockedProject(Long projectId, Long userId) {
		if (moveProjectRepository.softDeleteOwnedProject(projectId, userId) != 1) {
			throw new BusinessException(ErrorCode.PROJECT_NOT_FOUND);
		}
	}

	public ProjectDetails createProject(Long userId, String name, LocalDate moveDate, String address, String createKey) {
		String normalizedCreateKey = UUID.fromString(createKey).toString();
		MoveProject existing = moveProjectRepository
			.findByOwnerIdAndCreateKey(userId, normalizedCreateKey)
			.orElse(null);
		if (existing != null) {
			return resolveReplay(existing, userId);
		}

		MoveProject project = new MoveProject(userId, name, moveDate, address, normalizedCreateKey);
		try {
			projectCreationExecutor.insert(project);
		} catch (DuplicateKeyException exception) {
			MoveProject concurrentProject = moveProjectRepository
				.findByOwnerIdAndCreateKey(userId, normalizedCreateKey)
				.orElseThrow(() -> exception);
			return resolveReplay(concurrentProject, userId);
		}
		return findAccessible(project.getId(), userId);
	}

	public ProjectDetails createProject(Long userId, String name, LocalDate moveDate, String createKey) {
		return createProject(userId, name, moveDate, null, createKey);
	}

	private ProjectDetails resolveReplay(MoveProject project, Long userId) {
		if (project.getDeletedAt() != null) {
			throw new BusinessException(ErrorCode.PROJECT_CREATE_CONFLICT);
		}
		return findAccessible(project.getId(), userId);
	}

	private ProjectDetails findAccessible(Long projectId, Long userId) {
		return moveProjectRepository.findAccessibleProject(projectId, userId)
			.orElseThrow(() -> new BusinessException(ErrorCode.PROJECT_NOT_FOUND));
	}

	private ProjectDetails requireAccessible(Long projectId, Long userId) {
		return moveProjectRepository.findAccessibleProject(projectId, userId)
			.orElseGet(() -> {
				if (moveProjectRepository.findProject(projectId).isPresent()) {
					throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN);
				}
				throw new BusinessException(ErrorCode.PROJECT_NOT_FOUND);
			});
	}

	private ProjectDetails requireOwner(Long projectId, Long userId) {
		ProjectDetails project = moveProjectRepository.findProject(projectId)
			.orElseThrow(() -> new BusinessException(ErrorCode.PROJECT_NOT_FOUND));
		if (!project.ownerId().equals(userId)) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN);
		}
		return project;
	}

	public record ProjectPage(List<ProjectDetails> content, int page, int size,
		long totalElements, long totalPages) {
	}
}
