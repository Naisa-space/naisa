package com.naisa.domain.inquiry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.naisa.domain.inquiry.service.InquiryService;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:inquiry;MODE=MySQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InquiryIntegrationTest {
	@Autowired MockMvc mvc;
	@Autowired ObjectMapper json;
	@Autowired JdbcTemplate jdbc;

	@BeforeEach
	void clean() {
		jdbc.update("DELETE FROM inquiry");
	}

	private String body(String category, String title, String content, String email) throws Exception {
		Map<String, Object> map = new HashMap<>();
		map.put("category", category);
		map.put("title", title);
		map.put("content", content);
		map.put("email", email);
		return json.writeValueAsString(map);
	}

	private MockHttpServletRequestBuilder submit(String ip, String body) {
		return post("/api/inquiries").with(csrf()).with(request -> {
			request.setRemoteAddr(ip);
			return request;
		}).contentType("application/json").content(body);
	}

	private String signup(String loginId) throws Exception {
		String body = json.writeValueAsString(Map.of("loginId", loginId, "password", "abc12345!"));
		String response = mvc.perform(post("/api/auth/signup").with(csrf()).contentType("application/json").content(body))
			.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return json.readTree(response).at("/data/accessToken").asString();
	}

	@Test
	void anyoneCanSendAndMembersAreLinked() throws Exception {
		mvc.perform(submit("10.0.0.1", body("BUG", " 3D가 안 보여요 ", "크롬에서 3D 버튼을 누르면 하얀 화면이에요.", "")))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.id").isNumber());
		String token = signup("asker01");
		mvc.perform(submit("10.0.0.2", body("SUGGESTION", "기능 제안", "가구 색도 바꾸고 싶어요.", "me@example.com"))
			.header("Authorization", "Bearer " + token)).andExpect(status().isCreated());

		assertThat(jdbc.queryForObject("SELECT title FROM inquiry WHERE category = 'BUG'", String.class))
			.isEqualTo("3D가 안 보여요");
		assertThat(jdbc.queryForObject("SELECT email FROM inquiry WHERE category = 'BUG'", String.class)).isNull();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inquiry WHERE user_id IS NOT NULL", Integer.class))
			.isEqualTo(1);
		assertThat(jdbc.queryForList("SELECT client_hash FROM inquiry", String.class))
			.allSatisfy(hash -> assertThat(hash).hasSize(64).doesNotContain("10.0.0"));
	}

	@Test
	void rejectsInvalidInputAndMissingCsrf() throws Exception {
		mvc.perform(submit("10.0.0.3", body("BUG", "   ", "내용", null))).andExpect(status().isBadRequest());
		mvc.perform(submit("10.0.0.3", body("WHATEVER", "제목", "내용", null))).andExpect(status().isBadRequest());
		mvc.perform(submit("10.0.0.3", body("BUG", "제목", "x".repeat(2001), null))).andExpect(status().isBadRequest());
		mvc.perform(submit("10.0.0.3", body("BUG", "제목", "내용", "not-an-email"))).andExpect(status().isBadRequest());
		mvc.perform(post("/api/inquiries").contentType("application/json").content(body("BUG", "제목", "내용", null)))
			.andExpect(status().is4xxClientError());
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inquiry", Integer.class)).isZero();
	}

	@Test
	void limitsHowManyOnePersonSendsPerHour() throws Exception {
		for (int i = 0; i < InquiryService.HOURLY_LIMIT; i++) {
			mvc.perform(submit("10.0.0.4", body("QUESTION", "질문 " + i, "내용", null))).andExpect(status().isCreated());
		}
		mvc.perform(submit("10.0.0.4", body("QUESTION", "또 질문", "내용", null)))
			.andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.error.code").value("INQUIRY_429"));
		mvc.perform(submit("10.0.0.5", body("QUESTION", "다른 사람", "내용", null))).andExpect(status().isCreated());
	}

	@Test
	void adminListsAndResolvesInquiries() throws Exception {
		mvc.perform(submit("10.0.0.6", body("QUESTION", "평면도 질문", "PDF도 올릴 수 있나요?", "a@example.com")))
			.andExpect(status().isCreated());
		Long id = jdbc.queryForObject("SELECT id FROM inquiry", Long.class);
		String token = signup("helper01");

		mvc.perform(get("/api/admin/inquiries").header("Authorization", "Bearer " + token))
			.andExpect(status().isForbidden());
		jdbc.update("UPDATE app_user SET role = 'ADMIN' WHERE login_id = 'helper01'");

		mvc.perform(get("/api/admin/inquiries").param("status", "RECEIVED").header("Authorization", "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].title").value("평면도 질문"))
			.andExpect(jsonPath("$.data.content[0].email").value("a@example.com"))
			.andExpect(jsonPath("$.data.content[0].clientHash").doesNotExist());

		String resolve = json.writeValueAsString(Map.of("status", "RESOLVED", "memo", "이메일로 답변함"));
		mvc.perform(post("/api/admin/inquiries/" + id + "/status").with(csrf()).header("Authorization", "Bearer " + token)
				.contentType("application/json").content(resolve))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("RESOLVED"))
			.andExpect(jsonPath("$.data.adminMemo").value("이메일로 답변함"))
			.andExpect(jsonPath("$.data.handledAt").isNotEmpty());
		mvc.perform(get("/api/admin/inquiries").param("status", "RECEIVED").header("Authorization", "Bearer " + token))
			.andExpect(jsonPath("$.data.totalElements").value(0));

		String reopen = json.writeValueAsString(Map.of("status", "RECEIVED"));
		mvc.perform(post("/api/admin/inquiries/" + id + "/status").with(csrf()).header("Authorization", "Bearer " + token)
				.contentType("application/json").content(reopen))
			.andExpect(jsonPath("$.data.status").value("RECEIVED"))
			.andExpect(jsonPath("$.data.handledAt").isEmpty());
		mvc.perform(get("/api/admin/inquiries/999999").header("Authorization", "Bearer " + token))
			.andExpect(status().isNotFound());
	}
}
