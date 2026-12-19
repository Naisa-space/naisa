package com.naisa.domain.quote.domain;

import static com.naisa.domain.quote.domain.MatchAction.ACCEPT;
import static com.naisa.domain.quote.domain.MatchAction.ACCEPT_CANCEL;
import static com.naisa.domain.quote.domain.MatchAction.CANCEL_SELECTION;
import static com.naisa.domain.quote.domain.MatchAction.COMPLETE;
import static com.naisa.domain.quote.domain.MatchAction.REJECT;
import static com.naisa.domain.quote.domain.MatchAction.REJECT_CANCEL;
import static com.naisa.domain.quote.domain.MatchAction.REQUEST_CANCEL;
import static com.naisa.domain.quote.domain.MatchAction.START;
import static com.naisa.domain.quote.domain.MatchAction.allowedFor;
import static com.naisa.domain.quote.domain.MatchSide.COMPANY;
import static com.naisa.domain.quote.domain.MatchSide.REQUESTER;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class MatchActionTest {

	private static MovingMatch match(MatchState state) {
		MovingMatch match = new MovingMatch();
		ReflectionTestUtils.setField(match, "state", state);
		return match;
	}

	@Test
	void eachStateAllowsOnlyItsSide() {
		assertThat(allowedFor(match(MatchState.PENDING), REQUESTER)).containsExactly(CANCEL_SELECTION);
		assertThat(allowedFor(match(MatchState.PENDING), COMPANY)).containsExactly(ACCEPT, REJECT);
		assertThat(allowedFor(match(MatchState.CONFIRMED), REQUESTER)).containsExactly(REQUEST_CANCEL);
		assertThat(allowedFor(match(MatchState.CONFIRMED), COMPANY)).containsExactly(REQUEST_CANCEL, START);
		assertThat(allowedFor(match(MatchState.IN_PROGRESS), REQUESTER)).isEmpty();
		assertThat(allowedFor(match(MatchState.IN_PROGRESS), COMPANY)).containsExactly(COMPLETE);
		for (MatchState ended : new MatchState[] {MatchState.COMPLETED, MatchState.REJECTED, MatchState.CANCELLED,
			MatchState.EXPIRED}) {
			assertThat(allowedFor(match(ended), REQUESTER)).isEmpty();
			assertThat(allowedFor(match(ended), COMPANY)).isEmpty();
		}
	}

	@Test
	void onlyTheOtherSideAnswersCancelRequest() {
		MovingMatch match = match(MatchState.CANCEL_PENDING);
		ReflectionTestUtils.setField(match, "cancelRequestedSide", REQUESTER);
		assertThat(allowedFor(match, REQUESTER)).isEmpty();
		assertThat(allowedFor(match, COMPANY)).containsExactly(ACCEPT_CANCEL, REJECT_CANCEL);
		assertThat(REQUEST_CANCEL.alreadyDone(match, REQUESTER)).isTrue();
		assertThat(REQUEST_CANCEL.alreadyDone(match, COMPANY)).isFalse();
	}

	@Test
	void endedMatchesReleaseTheProjectAndCloseContacts() {
		assertThat(MatchState.occupyingStates()).containsExactly(MatchState.PENDING, MatchState.CONFIRMED,
			MatchState.CANCEL_PENDING, MatchState.IN_PROGRESS, MatchState.COMPLETED);
		assertThat(MatchState.PENDING.contactOpen()).isFalse();
		assertThat(MatchState.CANCELLED.contactOpen()).isFalse();
		assertThat(MatchState.CONFIRMED.contactOpen()).isTrue();
	}
}
