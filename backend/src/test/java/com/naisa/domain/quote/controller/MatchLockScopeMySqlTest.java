package com.naisa.domain.quote.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Connection;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * 매칭 상태 변경이 요청 행 밖의 부모 행(다른 업체·프로젝트)을 기다리지 않는지. 기다리면 그 행을 먼저 잡고
 * 요청을 기다리는 쪽과 교착이 된다. InnoDB는 외래키를 받치는 인덱스의 값이 바뀌면 부모 행에 공유 잠금을 건다.
 */
@Testcontainers(disabledWithoutDocker = true)
class MatchLockScopeMySqlTest extends MatchTestSupport implements MySqlQuoteDatabase {

	@Autowired
	DataSource dataSource;

	@Test
	void acceptDoesNotWaitForRivalCompany() throws Exception {
		long requestId = publishedRequest();
		long matchId = selected(requestId, submitted(partnerA, requestId, 800_000));
		long rival = submitted(partnerB, requestId, 700_000);
		acceptWhileLocked("SELECT c.id FROM moving_company c WHERE c.id = (SELECT company_id FROM quote_offer WHERE id = "
			+ rival + ") FOR UPDATE", matchId);
	}

	@Test
	void acceptDoesNotWaitForProject() throws Exception {
		long requestId = publishedRequest();
		long matchId = selected(requestId, submitted(partnerA, requestId, 800_000));
		acceptWhileLocked("SELECT id FROM move_project WHERE id = " + projectId + " FOR UPDATE", matchId);
	}

	private void acceptWhileLocked(String lock, long matchId) throws Exception {
		CompletableFuture<Integer> accept;
		Integer whileLocked;
		try (Connection holder = dataSource.getConnection()) {
			holder.setAutoCommit(false);
			try (var statement = holder.createStatement()) {
				statement.execute(lock);
			}
			accept = CompletableFuture.supplyAsync(() -> {
				try {
					return act(partnerA, PARTNER_MATCHES + matchId + "/accept").andReturn().getResponse().getStatus();
				}
				catch (Exception exception) {
					throw new IllegalStateException(exception);
				}
			});
			// 원본은 그대로 두고 사본에만 제한 시간을 건다. 원본을 끝내면 아직 도는 수락을 기다릴 수 없다.
			whileLocked = accept.copy().completeOnTimeout(null, 10, TimeUnit.SECONDS).join();
			holder.rollback();
			holder.setAutoCommit(true);
		}
		// 실패하더라도 수락이 끝난 뒤에 판정해 테스트 뒤의 DB 정리와 겹치지 않게 한다.
		accept.get(60, TimeUnit.SECONDS);
		assertThat(whileLocked).as("부모 행이 잠긴 동안에도 수락이 끝난다").isEqualTo(200);
		read(partnerA, PARTNER_MATCHES + matchId).andExpect(status().isOk());
	}
}
