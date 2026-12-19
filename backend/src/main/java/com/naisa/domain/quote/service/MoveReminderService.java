package com.naisa.domain.quote.service;

import java.time.LocalDate;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.quote.domain.MatchState;
import com.naisa.domain.quote.domain.MoveOutline;
import com.naisa.domain.quote.domain.MoveReminderDue;
import com.naisa.domain.quote.domain.MovingMatch;
import com.naisa.domain.quote.repository.MovingMatchRepository;
import com.naisa.domain.quote.repository.QuoteRequestRepository;

import lombok.RequiredArgsConstructor;

/** 확정된 이사 하나의 리마인드 */
@Service
@RequiredArgsConstructor
public class MoveReminderService {

	private final QuoteRequestRepository requestRepository;
	private final MovingMatchRepository matchRepository;
	private final ProjectService projectService;
	private final ApplicationEventPublisher events;

	/**
	 * 요청 행을 잠근 뒤 매칭과 이사일을 다시 읽고 알린다. 취소도 같은 행을 잠그므로, 대상을 찾은 뒤에
	 * 취소됐거나 일정이 바뀐 이사에는 보내지 않는다. 취소 요청에 답을 기다리는 동안에도 보내지 않는다.
	 */
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void remind(MovingMatch found, LocalDate moveDate) {
		requestRepository.lock(found.getProjectId(), found.getRequestId())
			.filter(request -> moveDate.equals(request.getMoveDate()))
			.filter(request -> projectService.isActiveProject(found.getProjectId()))
			.ifPresent(request -> matchRepository.findInProject(found.getId(), found.getProjectId())
				.filter(match -> match.getState() == MatchState.CONFIRMED)
				.ifPresent(match -> events.publishEvent(new MoveReminderDue(match.getId(), match.getProjectId(),
					match.getCompanyId(), MoveOutline.of(request)))));
	}
}
