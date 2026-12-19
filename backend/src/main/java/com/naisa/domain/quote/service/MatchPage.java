package com.naisa.domain.quote.service;

import java.util.List;

public record MatchPage<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

	static <T> MatchPage<T> of(List<T> content, int page, int size, long total) {
		return new MatchPage<>(content, page, size, total, (int) ((total + size - 1) / size));
	}
}
