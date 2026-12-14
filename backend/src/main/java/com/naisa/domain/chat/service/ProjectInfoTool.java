package com.naisa.domain.chat.service;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import com.naisa.domain.project.repository.ProjectDetails;
import com.naisa.domain.project.service.ProjectService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class ProjectInfoTool implements ChatTool {
	private final ProjectService projectService;
	private final ObjectMapper objectMapper;

	@Override public String name() { return "get_project"; }
	@Override public String description() { return "현재 워크스페이스의 프로젝트 이름, 이사일, 주소를 조회합니다."; }

	@Override
	public JsonNode execute(Context context) {
		ProjectDetails project = projectService.getProject(context.projectId(), context.userId());
		ObjectNode result = objectMapper.createObjectNode();
		result.put("name", project.name());
		if (project.moveDate() == null) result.putNull("moveDate"); else result.put("moveDate", project.moveDate().toString());
		if (project.address() == null) result.putNull("address"); else result.put("address", project.address());
		return result;
	}
}
