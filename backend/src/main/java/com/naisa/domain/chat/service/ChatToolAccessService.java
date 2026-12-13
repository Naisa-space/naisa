package com.naisa.domain.chat.service;

import org.springframework.stereotype.Service;

import com.naisa.domain.project.service.ProjectService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatToolAccessService {
	private final ProjectService projectService;

	public ChatTool.Context authorizedContext(Long projectId, Long userId) {
		projectService.getProject(projectId, userId);
		return new ChatTool.Context(projectId, userId);
	}
}
