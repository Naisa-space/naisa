package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;

/** 배치한 가구 → 이삿짐 목록 → 견적 요청으로 이어지고, 게시한 뒤에는 원본을 바꿔도 요청자·업체가 같은 내용을 보는지 */
class QuoteSnapshotFlowTest extends MatchTestSupport {

	@Test
	void publishedRequestKeepsFurnitureAndLayoutUntilRequestedAgain() throws Exception {
		jdbcTemplate.update("DELETE FROM moving_item WHERE project_id = ?", projectId);
		String items = "/api/projects/" + projectId + "/moving-items";
		JsonNode imported = data(mockMvc.perform(bearer(post(items + "/imports"), owner).with(csrf()))
			.andExpect(status().isOk())).get("inventory").get("items");
		assertThat(imported).hasSize(2);
		mockMvc.perform(json(post(items), owner, "{\"kind\":\"BOX\",\"name\":\"책 박스\",\"quantity\":3}"))
			.andExpect(status().isOk());

		long first = publishedRequest();
		String own = "/api/projects/" + projectId + "/quote-requests/";
		List<String> partnerViews = List.of(REQUESTS + "/" + first + "/inventory", REQUESTS + "/" + first + "/layout");
		List<String> ownerViews = List.of(own + first + "/inventory", own + first + "/layout");
		List<String> before = bodies(partnerViews, ownerViews);
		assertThat(before.getFirst()).contains("3인 소파", "의자", "책 박스", "\"quantity\":3", "1.296");
		assertThat(before.get(1)).contains("sofa-a", "chair-out");

		// 원본: 소파 수량·치수 변경, 나머지 삭제, 배치 비우기
		long sofa = 0;
		for (JsonNode item : imported) {
			if (item.get("name").asString().equals("3인 소파")) sofa = item.get("id").asLong();
		}
		mockMvc.perform(json(put(items + "/" + sofa), owner,
			"{\"kind\":\"FURNITURE\",\"name\":\"1인 소파\",\"quantity\":2,\"widthMm\":900,\"depthMm\":800,\"heightMm\":900}"))
			.andExpect(status().isOk());
		for (JsonNode item : data(read(owner, items)).get("items")) {
			if (item.get("id").asLong() == sofa) continue;
			mockMvc.perform(bearer(delete(items + "/" + item.get("id").asLong()), owner).with(csrf()))
				.andExpect(status().isOk());
		}
		jdbcTemplate.update("UPDATE workspace_document SET pages = '[]' WHERE project_id = ?", projectId);
		assertThat(bodies(partnerViews, ownerViews)).isEqualTo(before);

		// 게시한 조건은 고칠 수 없다. 취소하고 새 요청을 만들면 그때의 원본이 담긴다.
		mockMvc.perform(json(put(own + first), owner, "{\"memo\":\"몰래 변경\"}")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("QUOTE_409"));
		mockMvc.perform(json(post(own + first + "/cancel"), owner, "{\"reason\":\"조건 변경\"}")).andExpect(status().isOk());
		for (String path : partnerViews) read(partnerA, path).andExpect(status().isNotFound());
		long second = data(mockMvc.perform(json(post(own + first + "/re-request"), owner,
			"{\"createKey\":\"" + PartnerOfferIntegrationTest.key() + "\"}")).andExpect(status().isOk())).get("id").asLong();
		mockMvc.perform(json(put(own + second), owner, "{\"memo\":\"짐이 줄었어요\"}")).andExpect(status().isOk());
		mockMvc.perform(bearer(post(own + second + "/publish"), owner).with(csrf())).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.previousRequestId").value(first));
		read(partnerA, REQUESTS + "/" + second).andExpect(jsonPath("$.data.memo").value("짐이 줄었어요"));
		read(partnerA, REQUESTS + "/" + second + "/inventory").andExpect(jsonPath("$.data.items.length()").value(1))
			.andExpect(jsonPath("$.data.items[0].name").value("1인 소파"))
			.andExpect(jsonPath("$.data.summary.totalQuantity").value(2));
		read(partnerA, REQUESTS + "/" + second + "/layout").andExpect(jsonPath("$.data.pageCount").value(0));
		assertThat(bodies(List.of(), ownerViews)).isEqualTo(before.subList(2, 4));
	}

	private List<String> bodies(List<String> partnerPaths, List<String> ownerPaths) throws Exception {
		List<String> bodies = new java.util.ArrayList<>();
		for (String path : partnerPaths) {
			bodies.add(read(partnerA, path).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
		}
		for (String path : ownerPaths) {
			bodies.add(read(owner, path).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
		}
		return bodies;
	}
}
