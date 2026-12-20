package com.naisa.domain.admin.service;

import java.util.List;

/** 관리자 운영 목록의 페이지 */
public record AdminPage<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

	public static <T> AdminPage<T> of(List<T> content, int page, int size, long total) {
		return new AdminPage<>(content, page, size, total, (int) ((total + size - 1) / size));
	}
}
