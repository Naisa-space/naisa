package com.naisa.domain.chat.service;

import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.naisa.domain.mibt.domain.MibtCatalog;
import com.naisa.domain.mibt.domain.MibtPreference;
import com.naisa.domain.mibt.domain.MibtResult;
import com.naisa.domain.mibt.service.MibtResultService;
import com.naisa.domain.mibt.service.ProjectMibtService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class DefaultMibtTasteLookup implements MibtTasteLookup {
	private final MibtResultService resultService;
	private final ProjectMibtService projectMibtService;
	private final MibtCatalog catalog;

	@Override
	public Optional<Taste> find(Long projectId, Long userId) {
		try {
			var applied = projectMibtService.findApplied(projectId, userId);
			MibtResult result = applied.orElseGet(() -> resultService.getLatest(userId));
			String name = result.getResultType() != null
				? catalog.type(result.getResultType()).name()
				: MibtPreference.from(result, catalog).primaryTypes().stream()
					.map(MibtPreference.TypeRecommendation::name).collect(Collectors.joining(" · "));
			if (name == null || name.isBlank()) return Optional.empty();
			return Optional.of(new Taste(name, applied.isPresent() ? "PROJECT" : "LATEST_USER_RESULT"));
		}
		catch (BusinessException exception) {
			if (exception.getErrorCode() != ErrorCode.MIBT_RESULT_NOT_FOUND) throw exception;
			return Optional.empty();
		}
	}
}
