package com.naisa.domain.project.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.share.service.LayoutShareService;

import lombok.RequiredArgsConstructor;

/** 프로젝트 삭제와 외부 공유 차단을 하나의 트랜잭션으로 조율한다. */
@Service
@RequiredArgsConstructor
public class ProjectDeletionService {

	private final ProjectService projectService;
	private final LayoutShareService layoutShareService;

	@Transactional
	public void deleteProject(Long projectId, Long userId) {
		projectService.lockOwnedActiveProject(projectId, userId);
		layoutShareService.revokeAllForProject(projectId);
		projectService.deleteLockedProject(projectId, userId);
	}
}
