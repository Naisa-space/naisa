package com.naisa.domain.mibt.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.mibt.domain.MibtCatalog;
import com.naisa.domain.mibt.domain.MibtMode;
import com.naisa.domain.mibt.domain.MibtResult;
import com.naisa.domain.mibt.repository.MibtResultRepository;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.service.UserService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MibtResultService {
	private final MibtScoringService scoringService;
	private final MibtClassificationService classificationService;
	private final MibtResultRepository resultRepository;
	private final UserService userService;
	private final MibtCatalog catalog;

	@Transactional
	public Submission submit(Long userId, MibtMode mode, String questionVersion,
		List<MibtScoringService.Answer> answers) {
		MibtScoringService.ScoreCard scores = scoringService.score(mode, questionVersion, answers);
		MibtClassificationService.Classification classification = classificationService.classify(scores);
		AppUser user = userService.lockForMibtUpdate(userId);
		MibtResult result = new MibtResult(userId, mode, classification.primaryType(),
			String.join(",", classification.tiedTypes()), String.join(",", classification.nearbyTypes()),
			questionVersion, MibtCatalog.SCORING_VERSION,
			LocalDateTime.now(ZoneOffset.UTC));
		result.captureScores(mode.getTestVersion(), MibtCatalog.TYPE_VERSION,
			catalog.storeScores(classification.percentages()));
		resultRepository.insert(result);
		userService.completeMibt(user, result.getId());
		return new Submission(result, classification);
	}

	@Transactional(readOnly = true)
	public MibtResult getOwned(Long userId, Long resultId) {
		MibtResult result = resultRepository.findById(resultId)
			.orElseThrow(() -> new BusinessException(ErrorCode.MIBT_RESULT_NOT_FOUND));
		if (!result.getUserId().equals(userId)) {
			throw new BusinessException(ErrorCode.MIBT_RESULT_FORBIDDEN);
		}
		return result;
	}

	@Transactional(readOnly = true)
	public MibtResult getLatest(Long userId) {
		AppUser user = userService.getUser(userId);
		if (user.getLatestMibtResultId() == null) {
			throw new BusinessException(ErrorCode.MIBT_RESULT_NOT_FOUND);
		}
		return resultRepository.findOwned(user.getLatestMibtResultId(), userId)
			.orElseThrow(() -> new BusinessException(ErrorCode.MIBT_RESULT_NOT_FOUND));
	}

	@Transactional(readOnly = true)
	public List<MibtResult> getHistory(Long userId) {
		return resultRepository.findAllByUserId(userId);
	}

	@Transactional(readOnly = true)
	public Optional<MibtResult> findLatest(Long userId, Long latestResultId) {
		if (latestResultId == null) {
			return Optional.empty();
		}
		return resultRepository.findOwned(latestResultId, userId);
	}

	@Transactional
	public void skipOnboarding(Long userId) {
		userService.skipMibtOnboarding(userId);
	}

	public record Submission(MibtResult result, MibtClassificationService.Classification classification) {
	}
}
