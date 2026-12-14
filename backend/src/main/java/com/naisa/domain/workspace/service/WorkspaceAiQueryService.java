package com.naisa.domain.workspace.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.workspace.repository.WorkspaceDocumentRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class WorkspaceAiQueryService {
	private final ProjectService projectService;
	private final WorkspaceDocumentRepository documentRepository;
	private final ObjectMapper objectMapper;

	@Transactional(readOnly = true)
	public JsonNode findPages(Long projectId, Long userId) {
		projectService.getProject(projectId, userId);
		return documentRepository.find(projectId)
			.map(document -> objectMapper.readTree(document.pages()))
			.orElseGet(() -> objectMapper.createArrayNode());
	}
}
