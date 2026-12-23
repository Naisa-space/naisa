package com.naisa.domain.inquiry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.UUID;
import java.io.ByteArrayOutputStream;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.naisa.domain.inquiry.service.InquiryService;
import com.naisa.domain.inquiry.domain.InquiryCategory;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.workspace.service.WorkspaceDocumentService;
import com.naisa.domain.workspace.domain.EditOperation;
import com.naisa.domain.floorplan.service.FloorPlanImageService;
import com.naisa.global.exception.BusinessException;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:inquiry;MODE=MySQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InquiryIntegrationTest {
	@Autowired MockMvc mvc;
	@Autowired ObjectMapper json;
	@Autowired JdbcTemplate jdbc;
	@Autowired InquiryService inquiries;
	@Autowired ProjectService projects;
	@Autowired WorkspaceDocumentService documents;
	@Autowired TransactionTemplate transaction;
	@Autowired FloorPlanImageService floorPlans;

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

	private String account() throws Exception {
		return signup("u" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
	}

	private Long userId(String token) throws Exception {
		String response = mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token))
			.andReturn().getResponse().getContentAsString();
		return json.readTree(response).at("/data/id").asLong();
	}

	private byte[] png() throws Exception {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB), "png", bytes);
		return bytes.toByteArray();
	}

	@Test
	void photosAndWorkspaceArePrivateAndDoNotGrantEditingAccess() throws Exception {
		String owner = account(), stranger = account(), admin = account();
		Long ownerId = userId(owner), adminId = userId(admin);
		jdbc.update("UPDATE app_user SET role = 'ADMIN' WHERE id = ?", adminId);
		Long workspaceId = projects.createProject(ownerId, "문의 테스트", null, UUID.randomUUID().toString()).id();
		var before = documents.open(workspaceId, ownerId);
		String imageId = UUID.randomUUID().toString();
		floorPlans.upload(workspaceId, ownerId, imageId, png());
		var value = json.createObjectNode();
		value.putObject("floorPlan").put("imageId", imageId).put("width", 5000).put("depth", 4000);
		documents.edit(workspaceId, ownerId, UUID.randomUUID().toString(), List.of(new EditOperation(
			EditOperation.Type.set, EditOperation.Target.page, before.pages().get(0).path("id").asString(), null, null, value)));
		before = documents.open(workspaceId, ownerId);
		String request = json.writeValueAsString(Map.of("category", "BUG", "title", "사진 문의", "content", "배치 확인", "workspaceId", workspaceId));
		String receipt = mvc.perform(multipart("/api/inquiries").file(new MockMultipartFile("request", "", "application/json", request.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
			.file(new MockMultipartFile("photos", "untrusted.svg", "text/plain", png()))
			.with(csrf()).header("Authorization", "Bearer " + owner))
			.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		long inquiryId = json.readTree(receipt).at("/data/id").asLong();
		Long photoId = jdbc.queryForObject("SELECT id FROM inquiry_photo WHERE inquiry_id = ?", Long.class, inquiryId);
		String photoPath = "/api/inquiries/" + inquiryId + "/photos/" + photoId;
		for (String token : List.of(owner, admin)) {
			byte[] image = mvc.perform(get(photoPath).header("Authorization", "Bearer " + token))
				.andExpect(status().isOk()).andExpect(header().string("Content-Type", "image/jpeg"))
				.andExpect(header().string("Cache-Control", "no-store")).andReturn().getResponse().getContentAsByteArray();
			assertThat(ImageIO.read(new java.io.ByteArrayInputStream(image)).getWidth()).isEqualTo(3);
		}
		mvc.perform(get(photoPath)).andExpect(status().is4xxClientError());
		mvc.perform(get(photoPath).header("Authorization", "Bearer " + stranger)).andExpect(status().isForbidden());
		mvc.perform(get("/api/inquiries/" + inquiryId + "/photos").header("Authorization", "Bearer " + stranger)).andExpect(status().isForbidden());
		String workspacePath = "/api/admin/inquiries/" + inquiryId + "/workspace";
		mvc.perform(get(workspacePath + "/floor-plan-images/" + imageId).header("Authorization", "Bearer " + admin))
			.andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"));
		mvc.perform(get(workspacePath + "/floor-plan-images/" + UUID.randomUUID()).header("Authorization", "Bearer " + admin))
			.andExpect(status().isNotFound());
		mvc.perform(get("/api/projects/" + workspaceId + "/floor-plan-images/" + imageId).header("Authorization", "Bearer " + admin))
			.andExpect(status().isForbidden());
		mvc.perform(get(workspacePath).header("Authorization", "Bearer " + owner)).andExpect(status().isForbidden());
		mvc.perform(get(workspacePath).header("Authorization", "Bearer " + admin))
			.andExpect(status().isOk()).andExpect(jsonPath("$.data.workspaceId").value(workspaceId))
			.andExpect(jsonPath("$.data.pages[0].id").value(before.pages().get(0).get("id").asString()));
		mvc.perform(get("/api/admin/inquiries/" + inquiryId).header("Authorization", "Bearer " + admin))
			.andExpect(jsonPath("$.data.workspaceAvailable").value(true)).andExpect(jsonPath("$.data.photoCount").value(1));
		mvc.perform(put("/api/projects/" + workspaceId).with(csrf()).header("Authorization", "Bearer " + admin)
			.contentType("application/json").content("{\"name\":\"침입\"}" )).andExpect(status().isForbidden());
		mvc.perform(post("/api/projects/" + workspaceId + "/versions").with(csrf()).header("Authorization", "Bearer " + admin)
			.contentType("application/json").content("{}" )).andExpect(status().isForbidden());
		assertThatThrownBy(() -> documents.edit(workspaceId, adminId, UUID.randomUUID().toString(), List.of()))
			.isInstanceOf(BusinessException.class);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM project_member WHERE project_id = ? AND user_id = ?", Integer.class, workspaceId, adminId)).isZero();
		assertThat(documents.open(workspaceId, ownerId).seq()).isEqualTo(before.seq());
		jdbc.update("UPDATE move_project SET deleted_at = CURRENT_TIMESTAMP WHERE id = ?", workspaceId);
		mvc.perform(get(workspacePath).header("Authorization", "Bearer " + admin)).andExpect(status().isNotFound());
		mvc.perform(get(workspacePath + "/floor-plan-images/" + imageId).header("Authorization", "Bearer " + admin)).andExpect(status().isNotFound());
		mvc.perform(get("/api/admin/inquiries/" + inquiryId).header("Authorization", "Bearer " + admin))
			.andExpect(jsonPath("$.data.workspaceId").value(workspaceId)).andExpect(jsonPath("$.data.workspaceAvailable").value(false));
		mvc.perform(get(photoPath).header("Authorization", "Bearer " + admin)).andExpect(status().isOk());
		jdbc.update("UPDATE app_user SET role = 'USER' WHERE id = ?", adminId);
		mvc.perform(get(photoPath).header("Authorization", "Bearer " + admin)).andExpect(status().isForbidden());
		mvc.perform(get(workspacePath).header("Authorization", "Bearer " + admin)).andExpect(status().isForbidden());
	}

	@Test
	void rejectsForeignWorkspaceAnonymousAttachmentsAndInvalidPhotos() throws Exception {
		String owner = account(), stranger = account();
		Long workspaceId = projects.createProject(userId(owner), "비공개", null, UUID.randomUUID().toString()).id();
		String request = json.writeValueAsString(Map.of("category", "QUESTION", "title", "연결", "content", "내용", "workspaceId", workspaceId));
		mvc.perform(submit("10.0.1.1", request).header("Authorization", "Bearer " + stranger)).andExpect(status().isForbidden());
		mvc.perform(submit("10.0.1.1", request)).andExpect(status().isUnauthorized());
		String simple = body("BUG", "첨부", "내용", null);
		for (byte[] invalid : List.of(new byte[0], "<svg/>".getBytes(), new byte[10 * 1024 * 1024 + 1])) {
			mvc.perform(multipart("/api/inquiries").file(new MockMultipartFile("request", "", "application/json", simple.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
				.file(new MockMultipartFile("photos", "photo.png", "image/png", invalid)).with(csrf()).header("Authorization", "Bearer " + owner))
				.andExpect(status().is(invalid.length > 10 * 1024 * 1024 ? 413 : 400));
		}
		mvc.perform(multipart("/api/inquiries").file(new MockMultipartFile("request", "", "application/json", simple.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
			.file(new MockMultipartFile("photos", "photo.png", "image/png", png())).with(csrf())).andExpect(status().isUnauthorized());
		var tooMany = multipart("/api/inquiries").file(new MockMultipartFile("request", "", "application/json", simple.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
		for (int i = 0; i < 4; i++) tooMany.file(new MockMultipartFile("photos", "photo.png", "image/png", png()));
		mvc.perform(tooMany.with(csrf()).header("Authorization", "Bearer " + owner)).andExpect(status().isBadRequest());
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inquiry", Integer.class)).isZero();
	}

	@Test
	void rollbackRemovesPhotoFilesAndLegacyInquiryHasNoAttachments() throws Exception {
		String owner = account();
		Long id = userId(owner);
		byte[] image = png();
		String[] key = new String[1];
		assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
			inquiries.submit(id, "127.0.0.1", InquiryCategory.BUG, "실패", "내용", null, null, List.of(image));
			key[0] = jdbc.queryForObject("SELECT object_key FROM inquiry_photo", String.class);
			throw new IllegalStateException("rollback");
		})).isInstanceOf(IllegalStateException.class);
		assertThat(java.nio.file.Files.exists(java.nio.file.Path.of("build/test-files", key[0]))).isFalse();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inquiry", Integer.class)).isZero();
		mvc.perform(submit("10.0.0.9", body("QUESTION", "기존 문의", "내용", null))).andExpect(status().isCreated());
		jdbc.update("UPDATE app_user SET role = 'ADMIN' WHERE id = ?", id);
		Long inquiryId = jdbc.queryForObject("SELECT id FROM inquiry", Long.class);
		mvc.perform(get("/api/admin/inquiries/" + inquiryId).header("Authorization", "Bearer " + owner))
			.andExpect(jsonPath("$.data.workspaceId").isEmpty()).andExpect(jsonPath("$.data.photoCount").value(0));
		mvc.perform(get("/api/admin/inquiries/" + inquiryId + "/workspace").header("Authorization", "Bearer " + owner)).andExpect(status().isNotFound());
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
