package com.naisa.domain.mibt.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.mibt.domain.MibtMode;
import com.naisa.domain.mibt.domain.MibtCatalog;
import com.naisa.domain.mibt.domain.MibtQuestion;
import com.naisa.domain.mibt.domain.MibtResult;
import com.naisa.domain.mibt.domain.MibtPreference;
import com.naisa.domain.mibt.service.MibtQuestionService;
import com.naisa.domain.mibt.service.MibtResultService;
import com.naisa.domain.mibt.service.MibtScoringService;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import org.springframework.security.core.annotation.AuthenticationPrincipal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/mibt")
@RequiredArgsConstructor
public class MibtController {
	private final MibtQuestionService questionService;
	private final MibtResultService resultService;
	private final MibtCatalog catalog;

	@GetMapping("/questions")
	public ApiResponse<QuestionSetResponse> getQuestions(@RequestParam MibtMode mode) {
		return ApiResponse.ok(QuestionSetResponse.from(questionService.getActiveQuestions(mode)));
	}

	@PostMapping("/results")
	public ApiResponse<ResultResponse> submit(@AuthenticationPrincipal NaisaOAuth2User principal,
		@Valid @RequestBody SubmitRequest request) {
		MibtResultService.Submission submission = resultService.submit(principal.userId(), request.mode(),
			request.questionVersion(), request.answers().stream()
				.map(answer -> new MibtScoringService.Answer(answer.questionId(), answer.optionId())).toList());
		return ApiResponse.ok(ResultResponse.from(submission.result(), catalog));
	}

	@GetMapping("/results/latest")
	public ApiResponse<ResultResponse> getLatest(@AuthenticationPrincipal NaisaOAuth2User principal) {
		return ApiResponse.ok(ResultResponse.from(resultService.getLatest(principal.userId()), catalog));
	}

	@GetMapping("/results/{resultId}")
	public ApiResponse<ResultResponse> getResult(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable Long resultId) {
		return ApiResponse.ok(ResultResponse.from(resultService.getOwned(principal.userId(), resultId), catalog));
	}

	@GetMapping("/results")
	public ApiResponse<List<ResultResponse>> getHistory(@AuthenticationPrincipal NaisaOAuth2User principal) {
		return ApiResponse.ok(resultService.getHistory(principal.userId()).stream()
			.map(result -> ResultResponse.from(result, catalog)).toList());
	}

	@PostMapping("/onboarding/skip")
	public ApiResponse<Void> skipOnboarding(@AuthenticationPrincipal NaisaOAuth2User principal) {
		resultService.skipOnboarding(principal.userId());
		return ApiResponse.ok();
	}

	public record SubmitRequest(@NotNull MibtMode mode,
		@NotBlank String questionVersion, @NotEmpty List<@NotNull @Valid AnswerRequest> answers) {
	}

	public record AnswerRequest(@NotBlank String questionId, @NotBlank String optionId) {
	}

	public record ResultResponse(Long id, MibtMode mode, String resultType, List<String> tiedTypes,
		List<String> nearbyTypes, String questionVersion, String scoringVersion,
		java.time.LocalDateTime completedAt, MibtPreference.TypeRecommendation recommendation,
		int testVersion, String typeVersion, MibtPreference preference) {
		static ResultResponse from(MibtResult result, MibtCatalog catalog) {
			MibtPreference preference = MibtPreference.from(result, catalog);
			return new ResultResponse(result.getId(), result.getMode(), result.getResultType(),
				preference.primaryTypes().stream().map(MibtPreference.TypeRecommendation::id).toList(),
				preference.secondaryTypes().stream().map(MibtPreference.TypeRecommendation::id).toList(),
				result.getQuestionVersion(), result.getScoringVersion(), result.getCompletedAt(),
				result.getResultType() == null ? null : MibtPreference.TypeRecommendation.from(
					catalog.type(result.getResultType()), catalog, result.getScoringVersion()),
				result.getTestVersion(), result.getTypeVersion(), preference);
		}
	}

	@GetMapping("/types")
	public ApiResponse<List<MibtPreference.TypeRecommendation>> getTypes() {
		return ApiResponse.ok(catalog.typeIds().stream().map(id -> MibtPreference.TypeRecommendation.from(
			catalog.type(id), catalog, MibtCatalog.SCORING_VERSION)).toList());
	}

	public record QuestionSetResponse(MibtMode mode, String version, int testVersion, int totalCount,
		List<QuestionResponse> questions) {
		static QuestionSetResponse from(MibtQuestionService.QuestionSet set) {
			return new QuestionSetResponse(set.mode(), set.version(), set.mode().getTestVersion(), set.questions().size(),
				set.questions().stream().map(QuestionResponse::from).toList());
		}
	}

	public record QuestionResponse(String id, String text, MibtQuestion.DisplayMode displayMode,
		int displayOrder, List<OptionResponse> options) {
		static QuestionResponse from(MibtQuestion question) {
			return new QuestionResponse(question.id(), question.question(), question.mode(),
				parseDisplayOrder(question.id()), question.options().stream().map(OptionResponse::from).toList());
		}

		private static int parseDisplayOrder(String id) {
			return Integer.parseInt(id.substring(1));
		}
	}

	public record OptionResponse(String id, String label, int displayOrder, String imageUrl,
		String imageAlt) {
		static OptionResponse from(MibtQuestion.Option option) {
			String imageUrl = option.image() == null ? null : "/mibt/images/v2/" + option.image().substring("images/".length());
			return new OptionResponse(option.id(), option.label(),
				option.id().charAt(option.id().length() - 1) - 'A' + 1,
				imageUrl, option.image() == null ? null : option.label());
		}
	}
}
