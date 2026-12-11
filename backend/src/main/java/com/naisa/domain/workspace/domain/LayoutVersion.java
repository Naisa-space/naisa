package com.naisa.domain.workspace.domain;

import java.time.LocalDateTime;

/**
 * 워크스페이스 버전 하나의 요약. 페이지는 따로 읽는다.
 *
 * @param name 자동 버전이면 {@code null}
 * @param throughSeq 이 버전에 반영된 마지막 편집 순번
 */
public record LayoutVersion(Long id, Integer versionNo, String name, Long throughSeq, Integer pageCount,
	Long savedById, String savedByName, LocalDateTime createdAt) {

	public static final int NAME_MAX = 40;

	public boolean auto() {
		return name == null;
	}
}
