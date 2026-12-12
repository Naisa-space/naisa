package com.naisa.domain.mibt.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.mibt.domain.MibtCatalog;
import com.naisa.domain.mibt.domain.MibtMode;
import com.naisa.domain.mibt.domain.MibtQuestion;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MibtQuestionService {
	private final MibtCatalog catalog;

	@Transactional(readOnly = true)
	public QuestionSet getActiveQuestions(MibtMode mode) {
		return new QuestionSet(mode, mode.getActiveQuestionVersion(), catalog.questions(mode));
	}

	public record QuestionSet(MibtMode mode, String version, List<MibtQuestion> questions) {
	}
}
