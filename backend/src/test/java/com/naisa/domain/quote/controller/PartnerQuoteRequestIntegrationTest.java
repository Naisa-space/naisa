package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.naisa.domain.user.domain.AppUser;

/** 16단계 업체용 견적 요청 조회. 대상 업체 규칙과 공개 범위를 HTTP로 확인한다. */
class PartnerQuoteRequestIntegrationTest extends PartnerQuoteTestSupport {

	@Test
	void listShowsOnlyRequestsTheCompanyIsEligibleFor() throws Exception {
		long seoulHome = publishedRequest();
		long busanOffice = publishedRequest(createProject(owner), "BUSAN", "OFFICE", 12);

		read(partnerA, REQUESTS).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].id").value(seoulHome))
			.andExpect(jsonPath("$.data.content[0].fromRegion").value("SEOUL"));
		// 이사 유형을 정하지 않은 업체는 지역만 본다. 최근 게시 순
		read(partnerB, REQUESTS).andExpect(jsonPath("$.data.totalElements").value(2))
			.andExpect(jsonPath("$.data.content[0].id").value(busanOffice));
		read(partnerB, REQUESTS + "?page=1&size=1").andExpect(jsonPath("$.data.content[0].id").value(seoulHome))
			.andExpect(jsonPath("$.data.totalPages").value(2));
		read(partner("다이사", List.of("JEJU"), List.of()), REQUESTS)
			.andExpect(jsonPath("$.data.totalElements").value(0));
	}

	@Test
	void listDropsClosedRequestsAndPausedCompanies() throws Exception {
		long id = publishedRequest();
		setCompany(partnerA, "business_status", "PAUSED");
		read(partnerA, REQUESTS).andExpect(jsonPath("$.data.totalElements").value(0));
		// 상태 정리 작업이 돌기 전이라도 마감 시각이 지나면 보이지 않는다.
		jdbcTemplate.update("UPDATE quote_request SET closes_at = TIMESTAMP '2020-01-01 00:00:00' WHERE id = ?", id);
		read(partnerB, REQUESTS).andExpect(jsonPath("$.data.totalElements").value(0));
	}

	@Test
	void onlyOperablePartnersCanList() throws Exception {
		read(owner, REQUESTS).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("AUTH_PARTNER_403"));
		setCompany(partnerA, "service_status", "SUSPENDED");
		read(partnerA, REQUESTS).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.error.code").value("PARTNER_SUSPENDED"));
	}

	@Test
	void listFiltersByRegionMoveDateAndMoveType() throws Exception {
		long home = publishedRequest();
		long office = publishedRequest(createProject(owner), "BUSAN", "OFFICE", 20);
		assertOnly("fromRegion=BUSAN", office);
		assertOnly("moveType=HOME", home);
		assertOnly("moveDateFrom=" + today().plusDays(11), office);
		assertOnly("moveDateTo=" + today().plusDays(10), home);
		assertOnly("fromRegion=SEOUL&toRegion=GYEONGGI&moveType=HOME&moveDateFrom=" + today().plusDays(10)
			+ "&moveDateTo=" + today().plusDays(10), home);
		// 서비스 지역 밖은 조건에 넣어도 나오지 않는다.
		read(partnerA, REQUESTS + "?fromRegion=BUSAN").andExpect(jsonPath("$.data.totalElements").value(0));
		for (String bad : List.of("fromRegion=MARS", "moveType=CLEANING", "moveDateFrom=2026-99-01",
			"moveDateFrom=2027-01-02&moveDateTo=2027-01-01", "size=101")) {
			read(partnerB, REQUESTS + "?" + bad).andExpect(status().isBadRequest());
		}
	}

	void assertOnly(String query, long id) throws Exception {
		read(partnerB, REQUESTS + "?" + query).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalElements").value(1))
			.andExpect(jsonPath("$.data.content[0].id").value(id));
	}

	@Test
	void detailHidesAddressesAndInternalIds() throws Exception {
		long id = publishedRequest();
		String body = read(partnerA, REQUESTS + "/" + id).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.status").value("OPEN"))
			.andExpect(jsonPath("$.data.fromRegion").value("SEOUL"))
			.andExpect(jsonPath("$.data.originCondition.floor").value(12))
			.andExpect(jsonPath("$.data.destinationCondition.parking").value("LIMITED"))
			.andExpect(jsonPath("$.data.schedule.preferredTime").value("MORNING"))
			.andExpect(jsonPath("$.data.services.serviceOptions[0]").value("FULL_PACKING"))
			.andExpect(jsonPath("$.data.memo").value("피아노 있음"))
			.andReturn().getResponse().getContentAsString();
		assertThat(body).doesNotContain("비밀", "1201호", "06236", "projectId", "createdBy", "layoutVersionId", "소유자");
	}

	@Test
	void detailIsHiddenFromNonTargetsAndUnpublishedRequests() throws Exception {
		long id = publishedRequest();
		AppUser jeju = partner("제주", List.of("JEJU"), List.of());
		read(jeju, REQUESTS + "/" + id).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("QUOTE_404"));
		read(partnerA, REQUESTS + "/" + (id + 999)).andExpect(status().isNotFound());
		read(owner, REQUESTS + "/" + id).andExpect(status().isForbidden());
		jdbcTemplate.update("UPDATE quote_request SET status = 'DRAFT', published_at = NULL WHERE id = ?", id);
		read(partnerA, REQUESTS + "/" + id).andExpect(status().isNotFound());
	}

	@Test
	void attachmentsStayAtPublishedSnapshotWithoutInternalIds() throws Exception {
		long id = publishedRequest();
		String inventory = data(read(partnerA, REQUESTS + "/" + id + "/inventory")).toString();
		String layout = data(read(partnerA, REQUESTS + "/" + id + "/layout")).toString();
		// 게시 뒤 원본 이삿짐과 배치를 바꿔도 업체가 보는 내용은 그대로다.
		jdbcTemplate.update("UPDATE moving_item SET name = '바뀐 품목', quantity = 9");
		jdbcTemplate.update("UPDATE workspace_document SET pages = '[]'");
		read(partnerA, REQUESTS + "/" + id + "/inventory").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.summary.itemCount").value(1))
			.andExpect(jsonPath("$.data.summary.totalVolumeM3").value(1.296))
			.andExpect(jsonPath("$.data.items[0].name").value("3인 소파"))
			.andExpect(jsonPath("$.data.items[0].quantity").value(1));
		assertThat(data(read(partnerA, REQUESTS + "/" + id + "/inventory")).toString()).isEqualTo(inventory);
		assertThat(data(read(partnerA, REQUESTS + "/" + id + "/layout")).toString()).isEqualTo(layout);
		assertThat(layout).contains("거실", "3인 소파").doesNotContain("versionId", "projectId");
		assertThat(inventory).doesNotContain("\"id\"", "roomId", "sourceFurnitureId", "createdAt");

		read(partner("제주", List.of("JEJU"), List.of()), REQUESTS + "/" + id + "/inventory").andExpect(status().isNotFound());
		read(owner, REQUESTS + "/" + id + "/layout").andExpect(status().isForbidden());
	}

	@Test
	void missingAttachmentsAreNull() throws Exception {
		long id = publishedRequest();
		jdbcTemplate.update("""
			UPDATE quote_request SET include_inventory = FALSE, inventory_snapshot = NULL, attach_layout = FALSE,
			  layout_version_id = NULL WHERE id = ?""", id);
		for (String name : List.of("inventory", "layout")) {
			read(partnerA, REQUESTS + "/" + id + "/" + name).andExpect(status().isOk())
				.andExpect(jsonPath("$.data").doesNotExist());
		}
	}

	/** 견적을 낸 업체는 모집이 끝나도 조건을 다시 볼 수 있고, 철회하거나 요청이 취소되면 닫힌다. */
	@Test
	void submitterKeepsReadingUntilWithdrawalOrCancellation() throws Exception {
		long id = publishedRequest();
		long offerId = submitted(partnerA, id, 800_000);
		jdbcTemplate.update("UPDATE quote_request SET status = 'CLOSED' WHERE id = ?", id);
		jdbcTemplate.update("DELETE FROM moving_company_region WHERE company_id = ?", companyId(partnerA));
		for (String path : List.of("", "/inventory", "/layout")) {
			read(partnerA, REQUESTS + "/" + id + path).andExpect(status().isOk());
			read(partnerB, REQUESTS + "/" + id + path).andExpect(status().isNotFound());
		}
		jdbcTemplate.update("UPDATE quote_request SET status = 'CANCELLED' WHERE id = ?", id);
		read(partnerA, REQUESTS + "/" + id).andExpect(status().isNotFound());
		read(partnerA, OFFERS + "/" + offerId).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.request.status").value("CANCELLED"));
		jdbcTemplate.update("UPDATE quote_request SET status = 'CLOSED' WHERE id = ?", id);
		withdraw(partnerA, offerId);
		read(partnerA, REQUESTS + "/" + id + "/inventory").andExpect(status().isNotFound());
	}

	/** 업체 목록과 요청자가 보는 대상 업체 목록이 같은 규칙인지 확인한다. */
	@Test
	void listAgreesWithTargetCompanies() throws Exception {
		List<AppUser> partners = List.of(partnerA, partnerB, partner("사무실", List.of("SEOUL"), List.of("OFFICE")),
			partner("제주", List.of("JEJU"), List.of(HOME)), partner("휴업", List.of("SEOUL"), List.of()));
		setCompany(partners.getLast(), "business_status", "PAUSED");
		long id = publishedRequest();
		String targets = data(read(owner, "/api/projects/" + projectId + "/quote-requests/" + id + "/targets"))
			.get("companies").toString();
		for (AppUser partner : partners) {
			boolean listed = data(read(partner, REQUESTS)).get("totalElements").asInt() == 1;
			assertThat(listed).isEqualTo(targets.contains("\"id\":" + companyId(partner) + ","));
		}
	}
}
