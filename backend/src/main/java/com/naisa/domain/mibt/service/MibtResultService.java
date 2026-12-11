package com.naisa.domain.mibt.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.mibt.domain.MibtCatalog;
import com.naisa.domain.mibt.domain.MibtMode;
import com.naisa.domain.mibt.domain.MibtResult;
import com.naisa.domain.mibt.repository.MibtResultRepository;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MibtResultService {
	private final MibtScoringService scoringService;
	private final MibtClassificationService classificationService;
	private final MibtResultRepository resultRepository;
	private final AppUserRepository userRepository;

	@Transactional
	public Submission submit(Long userId, MibtMode mode, String questionVersion,
		List<MibtScoringService.Answer> answers) {
		MibtScoringService.ScoreCard scores = scoringService.score(mode, questionVersion, answers);
		MibtClassificationService.Classification classification = classificationService.classify(scores);
		MibtResult result = new MibtResult(userId, mode, classification.primaryType(),
			String.join(",", classification.tiedTypes()), questionVersion, MibtCatalog.SCORING_VERSION,
			LocalDateTime.now(ZoneOffset.UTC));
		resultRepository.insert(result);
		AppUser user = findUser(userId);
		user.completeMibt(result.getId());
		userRepository.updateMibtState(user);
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
		AppUser user = findUser(userId);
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

	@Transactional
	public void skipOnboarding(Long userId) {
		AppUser user = findUser(userId);
		user.skipMibtOnboarding();
		userRepository.updateMibtState(user);
	}

	private AppUser findUser(Long userId) {
		return userRepository.findById(userId)
			.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}

	public record Submission(MibtResult result, MibtClassificationService.Classification classification) {
	}
}
