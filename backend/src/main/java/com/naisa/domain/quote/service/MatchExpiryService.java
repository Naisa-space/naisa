package com.naisa.domain.quote.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.quote.domain.MatchState;
import com.naisa.domain.quote.repository.MovingMatchRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/** 아무도 보지 않아도 1분마다 만료를 정리하고, 프로젝트 삭제 전에 남은 매칭을 확인한다. */
@Service
@RequiredArgsConstructor
public class MatchExpiryService {

	private final MatchLifecycle lifecycle;
	private final MovingMatchRepository matchRepository;

	@Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public void expireOverdue() {
		lifecycle.expireOverdue();
	}

	/** 업체의 답을 기다리거나 확정된 이사가 있으면 프로젝트를 지울 수 없다. 프로젝트 행을 잠근 뒤 부른다. */
	@Transactional
	public void requireDeletable(Long projectId) {
		if (matchRepository.findOccupying(projectId).filter(match -> match.getState() != MatchState.COMPLETED).isPresent()) {
			throw new BusinessException(ErrorCode.MATCH_ACTIVE_EXISTS,
				"진행 중인 업체 매칭이 있어 삭제할 수 없습니다. 매칭을 먼저 취소하거나 완료해 주세요.");
		}
	}
}
