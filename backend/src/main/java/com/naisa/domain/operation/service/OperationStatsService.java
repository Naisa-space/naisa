package com.naisa.domain.operation.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.admin.service.AdminPage;
import com.naisa.domain.admin.service.AdminPeriod;
import com.naisa.domain.operation.repository.OperationStatsRepository;
import com.naisa.domain.user.domain.UserRole;
import com.naisa.domain.user.service.UserService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/** 관리자 운영 통계. 기간을 비우면 오늘까지 30일이다. */
@Service
@RequiredArgsConstructor
public class OperationStatsService {

	static final int DEFAULT_DAYS = 30;
	static final int MAX_DAYS = 366;

	private final UserService userService;
	private final OperationStatsRepository repository;

	@Transactional(readOnly = true)
	public OperationStats overview(Long adminId, LocalDate from, LocalDate to) {
		userService.requireRole(adminId, UserRole.ADMIN);
		Range range = Range.of(from, to);
		return new OperationStats(range.from(), range.to(), repository.count(range.period()), repository.countOpenReports());
	}

	@Transactional(readOnly = true)
	public AdminPage<CompanyOperationStats> companies(Long adminId, LocalDate from, LocalDate to, String keyword,
		int page, int size) {
		userService.requireRole(adminId, UserRole.ADMIN);
		String q = keyword == null ? "" : keyword.strip();
		return AdminPage.of(repository.countByCompany(Range.of(from, to).period(), q, size, (long) page * size), page,
			size, repository.countCompanies(q));
	}

	/** 양 끝을 포함하는 한국 날짜 */
	private record Range(LocalDate from, LocalDate to) {

		static Range of(LocalDate from, LocalDate to) {
			LocalDate end = to == null ? LocalDate.now(AdminPeriod.KST) : to;
			LocalDate start = from == null ? end.minusDays(DEFAULT_DAYS - 1L) : from;
			if (ChronoUnit.DAYS.between(start, end) >= MAX_DAYS) {
				throw new BusinessException(ErrorCode.INVALID_INPUT, "기간은 " + MAX_DAYS + "일까지 고를 수 있습니다.");
			}
			return new Range(start, end);
		}

		AdminPeriod period() {
			return AdminPeriod.of(from, to);
		}
	}
}
