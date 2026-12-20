package com.naisa.domain.review.service;

import java.util.List;

public record ReviewPage(List<ReviewView> content, int page, int size, long totalElements, int totalPages) {

	static ReviewPage of(List<ReviewView> content, int page, int size, long total) {
		return new ReviewPage(content, page, size, total, (int) ((total + size - 1) / size));
	}
}
