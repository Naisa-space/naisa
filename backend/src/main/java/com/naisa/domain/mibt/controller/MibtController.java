package com.naisa.domain.mibt.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.mibt.domain.MibtMode;
import com.naisa.domain.mibt.domain.MibtQuestion;
import com.naisa.domain.mibt.service.MibtQuestionService;
import com.naisa.global.response.ApiResponse;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/mibt")
@RequiredArgsConstructor
public class MibtController {
	private final MibtQuestionService questionService;

	@GetMapping("/questions")
	public ApiResponse<QuestionSetResponse> getQuestions(@RequestParam MibtMode mode) {
		return ApiResponse.ok(QuestionSetResponse.from(questionService.getActiveQuestions(mode)));
	}

	public record QuestionSetResponse(MibtMode mode, String version, int totalCount,
		List<QuestionResponse> questions) {
		static QuestionSetResponse from(MibtQuestionService.QuestionSet set) {
			return new QuestionSetResponse(set.mode(), set.version(), set.questions().size(),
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
			String imageUrl = option.image() == null ? null : "/mibt/" + option.image();
			return new OptionResponse(option.id(), option.label(),
				option.id().charAt(option.id().length() - 1) - 'A' + 1,
				imageUrl, option.image() == null ? null : option.label());
		}
	}
}
