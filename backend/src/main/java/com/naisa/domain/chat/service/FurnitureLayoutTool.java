package com.naisa.domain.chat.service;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;

import com.naisa.domain.workspace.service.WorkspaceAiQueryService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class FurnitureLayoutTool implements ChatTool {
	private final WorkspaceAiQueryService workspaceQueryService;

	@Override public String name() { return "get_furniture_layout"; }
	@Override public String description() { return "현재 워크스페이스의 가구 규격, 위치, 회전, 보유 상태와 가구가 놓인 방, 겹침·문 막힘 같은 간섭 결과를 조회합니다."; }

	@Override
	public JsonNode execute(Context context) {
		return workspaceQueryService.findLayout(context.projectId(), context.userId());
	}
}
