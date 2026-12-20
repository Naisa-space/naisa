package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.naisa.domain.partner.service.PartnerCoverage;
import com.naisa.domain.quote.domain.QuoteOfferState;
import com.naisa.domain.quote.repository.MovingMatchRepository;
import com.naisa.domain.quote.repository.PartnerQuoteRequestRepository;
import com.naisa.domain.quote.repository.QuoteOfferRepository;
import com.naisa.domain.quote.repository.QuoteRequestRepository;
import com.naisa.domain.quote.service.PartnerRequestFilter;

/** 모집 마감(closesAt)과 견적 유효기간(validUntil)은 따로 끝난다. 경계 시각은 조회·변경 쿼리에 시각을 직접 넣어 본다. */
class QuoteBoundaryTest extends MatchTestSupport {

	private static final LocalDateTime EDGE = LocalDateTime.of(2030, 1, 1, 0, 0, 0, 500_000_000);

	@Autowired QuoteRequestRepository requestRepository;
	@Autowired PartnerQuoteRequestRepository partnerRequestRepository;
	@Autowired QuoteOfferRepository offerRepository;
	@Autowired MovingMatchRepository matchRepository;

	/** 마감된 요청에는 새로 내거나 고칠 수 없지만, 유효기간이 남은 견적은 비교하고 골라 확정할 수 있다. */
	@Test
	void closedRequestStillMatchesValidOffersOnly() throws Exception {
		Offers offers = threeOffers();
		long requestId = offers.requestId();
		withdraw(offers.third(), offers.withdrawn()).andExpect(status().isOk());
		LocalDateTime past = LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1);
		jdbcTemplate.update("UPDATE quote_request SET closes_at = ? WHERE id = ?", past, requestId);
		jdbcTemplate.update("UPDATE quote_offer SET valid_until = ? WHERE id = ?", past, offers.expired());

		submit(partner("늦은이사", List.of("SEOUL"), List.of()), requestId, UUID.randomUUID().toString(), offerBody(1))
			.andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("OFFER_CLOSED_409"));
		update(partnerA, offers.valid(), 1, offerBody(500_000)).andExpect(jsonPath("$.error.code").value("OFFER_CLOSED_409"));

		String base = "/api/projects/" + projectId + "/quote-requests/" + requestId + "/offers";
		read(owner, base).andExpect(jsonPath("$.data.requestStatus").value("CLOSED"))
			.andExpect(jsonPath("$.data.stateCounts.valid").value(1))
			.andExpect(jsonPath("$.data.stateCounts.expired").value(1))
			.andExpect(jsonPath("$.data.stateCounts.withdrawn").value(1));
		read(owner, base + "/compare?offerIds=" + offers.valid() + "," + offers.expired()).andExpect(status().isOk());
		for (long unavailable : List.of(offers.expired(), offers.withdrawn())) {
			int revision = jdbcTemplate.queryForObject("SELECT revision FROM quote_offer WHERE id = ?", Integer.class, unavailable);
			select(owner, projectId, requestId, unavailable, revision, PartnerOfferIntegrationTest.key())
				.andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("MATCH_OFFER_409"));
		}
		assertThat(count("SELECT COUNT(*) FROM moving_match")).isZero();
		long matchId = selected(requestId, offers.valid());
		act(partnerA, PARTNER_MATCHES + matchId + "/accept").andExpect(status().isOk());
		assertThat(requestStatus(requestId)).isEqualTo("MATCHED");
	}

	/** closesAt 시각부터 마감이다. 목록·마감 정리가 같은 순간에 바뀐다. */
	@Test
	void requestClosesExactlyAtTheDeadline() throws Exception {
		long requestId = publishedRequest();
		jdbcTemplate.update("UPDATE quote_request SET closes_at = ?", EDGE);
		var coverage = new PartnerCoverage(List.of("SEOUL"), List.of());
		var filter = new PartnerRequestFilter(null, null, null, null, null);
		Long company = companyId(partnerA);
		LocalDateTime before = EDGE.minusNanos(1_000_000);
		assertThat(partnerRequestRepository.countNew(company, coverage, filter, before)).isEqualTo(1);
		assertThat(requestRepository.findOverdue(projectId, before)).isEmpty();
		assertThat(requestRepository.close(requestId, before)).isZero();
		assertThat(partnerRequestRepository.countNew(company, coverage, filter, EDGE)).isZero();
		assertThat(requestRepository.findOverdue(projectId, EDGE)).hasSize(1);
		assertThat(requestRepository.close(requestId, EDGE)).isEqualTo(1);
		assertThat(requestStatus(requestId)).isEqualTo("CLOSED");
	}

	/** validUntil 시각까지 유효하다. 견적 상태·목록 거르기·매칭 확정·만료 정리가 같은 순간에 바뀐다. */
	@Test
	void offerStaysValidThroughItsLastInstant() throws Exception {
		long requestId = publishedRequest();
		long offerId = submitted(partnerA, requestId, 800_000);
		long matchId = selected(requestId, offerId);
		jdbcTemplate.update("UPDATE quote_offer SET valid_until = ?", EDGE);
		jdbcTemplate.update("UPDATE moving_match SET offer_valid_until = ?", EDGE);
		Long company = companyId(partnerA);
		var offer = offerRepository.findOwned(offerId, company).orElseThrow();
		LocalDateTime after = EDGE.plusNanos(1_000_000);
		assertThat(offer.stateAt(EDGE)).isEqualTo(QuoteOfferState.VALID);
		assertThat(offer.stateAt(after)).isEqualTo(QuoteOfferState.EXPIRED);
		for (LocalDateTime now : List.of(EDGE, after)) {
			boolean valid = now.equals(EDGE);
			assertThat(offerRepository.countOwned(company, QuoteOfferState.VALID, now)).isEqualTo(valid ? 1 : 0);
			assertThat(offerRepository.countOwned(company, QuoteOfferState.EXPIRED, now)).isEqualTo(valid ? 0 : 1);
			assertThat(matchRepository.findOverdue(now)).hasSize(valid ? 0 : 1);
		}
		assertThat(matchRepository.confirm(matchId, after)).isZero();
		assertThat(matchRepository.confirm(matchId, EDGE)).isEqualTo(1);
	}

	private record Offers(long requestId, long valid, long expired, long withdrawn,
		com.naisa.domain.user.domain.AppUser third) {
	}

	private Offers threeOffers() throws Exception {
		long requestId = publishedRequest();
		var third = partner("다이사", List.of("SEOUL"), List.of());
		return new Offers(requestId, submitted(partnerA, requestId, 800_000), submitted(partnerB, requestId, 700_000),
			submitted(third, requestId, 600_000), third);
	}
}
