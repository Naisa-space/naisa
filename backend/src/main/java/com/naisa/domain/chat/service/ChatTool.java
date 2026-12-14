package com.naisa.domain.chat.service;

import tools.jackson.databind.JsonNode;

public interface ChatTool {
	String name();
	String description();
	JsonNode execute(Context context);

	record Context(Long projectId, Long userId) { }
}
