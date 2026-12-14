package com.naisa.domain.chat.service;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import com.naisa.domain.mibt.domain.MibtCatalog;
import com.naisa.domain.mibt.domain.MibtResult;
import com.naisa.domain.mibt.domain.MibtType;
import com.naisa.domain.mibt.service.MibtResultService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class MyMibtTool implements ChatTool {
	private final MibtResultService resultService;
	private final MibtCatalog catalog;
	private final ObjectMapper objectMapper;

	@Override public String name() { return "get_my_mibt"; }
	@Override public String description() { return "로그인한 본인의 최신 완료 MIBT 유형과 추천 스타일을 조회합니다."; }

	@Override
	public JsonNode execute(Context context) {
		ObjectNode output = objectMapper.createObjectNode();
		try {
			MibtResult result = resultService.getLatest(context.userId());
			MibtType type = catalog.type(result.getResultType());
			output.put("available", true);
			output.put("resultType", result.getResultType());
			output.put("completedAt", result.getCompletedAt().toString());
			output.put("name", type.name());
			output.put("style", type.style());
			output.set("keywords", objectMapper.valueToTree(type.keywords()));
			output.set("colors", objectMapper.valueToTree(type.colors()));
			return output;
		}
		catch (BusinessException exception) {
			if (exception.getErrorCode() != ErrorCode.MIBT_RESULT_NOT_FOUND) throw exception;
			output.put("available", false);
			return output;
		}
	}
}
