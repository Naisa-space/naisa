package com.naisa.domain.quote.service;

import java.time.LocalDateTime;

import tools.jackson.databind.JsonNode;

/**
 * 견적 요청에 붙는 배치도. 작성 중에는 지금 워크스페이스 배치를 보여 주고({@code pinned=false}),
 * 게시하면 그 시점 배치를 이름 붙인 저장 버전(layout_version)으로 고정해 연결한다. 저장 버전은 바뀌지 않는다.
 */
public record QuoteLayout(boolean pinned, Long versionId, Integer versionNo, String versionName,
	LocalDateTime pinnedAt, int pageCount, JsonNode pages) {
}
