package com.naisa.domain.project.service;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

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

	public ProjectDetails createProject(Long userId, String name, LocalDate moveDate, String createKey) {
		String normalizedCreateKey = UUID.fromString(createKey).toString();
		MoveProject existing = moveProjectRepository
			.findByOwnerIdAndCreateKey(userId, normalizedCreateKey)
			.orElse(null);
		if (existing != null) {
			return resolveReplay(existing, userId);
		}

		MoveProject project = new MoveProject(userId, name, moveDate, normalizedCreateKey);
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

	private ProjectDetails resolveReplay(MoveProject project, Long userId) {
		if (project.getDeletedAt() != null) {
			throw new BusinessException(ErrorCode.PROJECT_CREATE_CONFLICT);
		}
		return findAccessible(project.getId(), userId);
	}

	private ProjectDetails findAccessible(Long projectId, Long userId) {
		return moveProjectRepository.findAccessibleProject(projectId, userId)
			.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}
}
