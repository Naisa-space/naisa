package com.naisa.domain.project.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.project.domain.MoveProject;
import com.naisa.domain.project.repository.MoveProjectRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class ProjectCreationExecutor {

	private final MoveProjectRepository moveProjectRepository;

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	MoveProject insert(MoveProject project) {
		moveProjectRepository.insert(project);
		return project;
	}
}
