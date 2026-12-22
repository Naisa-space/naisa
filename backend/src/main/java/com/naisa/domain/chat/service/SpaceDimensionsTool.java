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
	@Override public String description() {
		return "현재 워크스페이스의 페이지별 방 위치·가로·깊이·높이와 문·창 위치를 mm 단위로, 실제 북쪽 각도(north, 없으면 northUnknown)와 함께 조회합니다.";
	}

	@Override
	public JsonNode execute(Context context) {
		return workspaceQueryService.findSpaces(context.projectId(), context.userId());
	}
}
