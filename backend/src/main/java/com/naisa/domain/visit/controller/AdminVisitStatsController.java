package com.naisa.domain.visit.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.visit.service.VisitService;
import com.naisa.domain.visit.service.VisitStats;
import com.naisa.global.response.ApiResponse;

import lombok.RequiredArgsConstructor;

/** 관리자 방문자 통계. 화면은 없고 운영 확인용이다. from·to는 한국 날짜(양 끝 포함)이며 비우면 오늘까지 30일이다. */
@RestController
@RequiredArgsConstructor
public class AdminVisitStatsController {

	private final VisitService visitService;

	@GetMapping("/api/admin/visit-stats")
	public ApiResponse<VisitStats> stats(
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
		@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
		return ApiResponse.ok(visitService.stats(from, to));
	}
}
