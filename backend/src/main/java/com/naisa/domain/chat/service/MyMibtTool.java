package com.naisa.domain.chat.service;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import com.naisa.domain.mibt.domain.MibtCatalog;
import com.naisa.domain.mibt.domain.MibtResult;
import com.naisa.domain.mibt.domain.MibtPreference;
import com.naisa.domain.mibt.service.ProjectMibtService;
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
	private final ProjectMibtService projectMibtService;

	@Override public String name() { return "get_my_mibt"; }
	@Override public String description() { return "프로젝트에 적용한 취향을 우선하고, 없으면 본인의 최신 MIBT 취향·일치도·추천 소재를 조회합니다. 공동 대표는 동등하며 일치도는 확률이 아닙니다."; }

	@Override
	public JsonNode execute(Context context) {
		ObjectNode output = objectMapper.createObjectNode();
		try {
			var applied = projectMibtService.findApplied(context.projectId(), context.userId());
			MibtResult result = applied.orElseGet(() -> resultService.getLatest(context.userId()));
			MibtPreference preference = MibtPreference.from(result, catalog);
			output.put("available", true);
			output.put("source", applied.isPresent() ? "PROJECT" : "LATEST_USER_RESULT");
			output.put("resultType", result.getResultType());
			output.put("resultId", result.getId());
			output.put("testVersion", result.getTestVersion());
			output.put("questionVersion", result.getQuestionVersion());
			output.put("scoringVersion", result.getScoringVersion());
			output.put("completedAt", result.getCompletedAt().toString());
			output.set("preference", objectMapper.valueToTree(preference));
			output.put("scoreMeaning", "유형별 독립적인 취향 일치도이며 확률이 아닙니다. 공동 대표는 동등합니다.");
			// Keep the original flat fields for consumers of a single representative.
			if (result.getResultType() != null) {
				var type = catalog.type(result.getResultType());
				output.put("name", type.name());
				output.put("style", type.style());
				output.set("keywords", objectMapper.valueToTree(type.keywords()));
				output.set("colors", objectMapper.valueToTree(type.colors()));
			}

			return output;
		}
		catch (BusinessException exception) {
			if (exception.getErrorCode() != ErrorCode.MIBT_RESULT_NOT_FOUND) throw exception;
			output.put("available", false);
			return output;
		}
	}
}
