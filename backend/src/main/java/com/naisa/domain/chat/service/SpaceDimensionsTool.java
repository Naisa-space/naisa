package com.naisa.domain.chat.service;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;

import com.naisa.domain.workspace.service.WorkspaceAiQueryService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class SpaceDimensionsTool implements ChatTool {
	private final WorkspaceAiQueryService workspaceQueryService;

	@Override public String name() { return "get_space_dimensions"; }
	@Override public String description() { return "현재 워크스페이스에 저장된 페이지별 방의 위치·가로·깊이·높이와 문·창 위치를 mm 단위로 조회합니다."; }

	@Override
	public JsonNode execute(Context context) {
		return workspaceQueryService.findSpaces(context.projectId(), context.userId());
	}
}
