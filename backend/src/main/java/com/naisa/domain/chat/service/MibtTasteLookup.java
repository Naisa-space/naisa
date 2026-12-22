package com.naisa.domain.chat.service;

import java.util.Optional;

/**
 * 배치 추천에 붙일 사용자 MIBT 취향을 찾는다. 프로젝트에 적용한 결과가 먼저이고, 없으면 본인의 최신 결과다.
 * get_my_mibt와 같은 순서를 따르므로 모델이 본 취향과 화면에 표시되는 취향이 같다.
 */
@FunctionalInterface
public interface MibtTasteLookup {
	Optional<Taste> find(Long projectId, Long userId);

	/** @param name 공동 대표면 "A · B"처럼 이어 붙인 이름. @param source PROJECT 또는 LATEST_USER_RESULT. */
	record Taste(String name, String source) {}
}
