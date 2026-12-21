package com.naisa.domain.mibt.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.mibt.domain.MibtResult;
import com.naisa.domain.mibt.repository.MibtResultRepository;
import com.naisa.domain.mibt.repository.ProjectMibtRepository;
import com.naisa.domain.project.service.ProjectService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProjectMibtService {
	private final ProjectService projectService;
	private final MibtResultService resultService;
	private final MibtResultRepository resultRepository;
	private final ProjectMibtRepository preferenceRepository;

	@Transactional
	public MibtResult apply(Long projectId, Long userId, Long resultId) {
		projectService.lockOwnedActiveProject(projectId, userId);
		MibtResult result = resultService.getOwned(userId, resultId);
		LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
		if (preferenceRepository.findResultId(projectId).isPresent()) {
			preferenceRepository.update(projectId, resultId, userId, now);
		} else {
			preferenceRepository.insert(projectId, resultId, userId, now);
		}
		return result;
	}

	@Transactional(readOnly = true)
	public Optional<MibtResult> findApplied(Long projectId, Long userId) {
		projectService.getProject(projectId, userId);
		return preferenceRepository.findResultId(projectId).flatMap(resultRepository::findById);
	}
}
