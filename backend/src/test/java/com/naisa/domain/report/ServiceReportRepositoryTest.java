package com.naisa.domain.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.report.domain.ReportReason;
import com.naisa.domain.report.domain.ReportStatus;
import com.naisa.domain.report.domain.ReportTargetType;
import com.naisa.domain.report.domain.ServiceReport;
import com.naisa.domain.report.repository.ServiceReportRepository;
import com.naisa.domain.report.repository.ServiceReportRepository.NewReport;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;

/** 신고 저장 규칙. 테스트마다 되돌린다. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ServiceReportRepositoryTest {

	static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 1, 0);

	@Autowired ServiceReportRepository repository;
	@Autowired AppUserRepository userRepository;

	@Test
	void storesTargetReasonAndHandlesOnce() {
		Long reporter = user("신고자");
		Long admin = user("관리자");
		NewReport row = report(reporter, user("대상"));
		ServiceReport saved = repository.findById(row.id).orElseThrow();
		assertThat(saved.status()).isEqualTo(ReportStatus.RECEIVED);
		assertThat(saved.reason()).isEqualTo(ReportReason.ABUSE);
		assertThat(saved.createdAt()).isEqualTo(NOW);

		assertThat(repository.handle(row.id, ReportStatus.RESOLVED, admin, "경고함", NOW.plusHours(1))).isEqualTo(1);
		assertThat(repository.handle(row.id, ReportStatus.DISMISSED, reporter, "기각", NOW.plusHours(2))).isZero();
		ServiceReport handled = repository.findById(row.id).orElseThrow();
		assertThat(handled.status()).isEqualTo(ReportStatus.RESOLVED);
		assertThat(handled.handledBy()).isEqualTo(admin);
		assertThat(handled.handleReason()).isEqualTo("경고함");
	}

	/** 접수 상태 신고는 회원·대상마다 하나다. 처리한 뒤에는 다시 신고할 수 있다. */
	@Test
	void databaseKeepsOneOpenReportPerReporterAndTarget() {
		Long reporter = user("신고자");
		Long target = user("대상");
		NewReport first = report(reporter, target);
		repository.handle(first.id, ReportStatus.DISMISSED, reporter, "기각", NOW);
		assertThat(report(reporter, target).id).isNotEqualTo(first.id);
		assertThatThrownBy(() -> report(reporter, target)).isInstanceOf(DuplicateKeyException.class);
	}

	private NewReport report(Long reporter, Long target) {
		NewReport row = new NewReport();
		row.reporterId = reporter;
		row.targetType = ReportTargetType.MEMBER;
		row.targetId = target;
		row.targetUserId = target;
		row.reason = ReportReason.ABUSE;
		row.now = NOW;
		repository.insert(row);
		return row;
	}

	private Long user(String name) {
		return userRepository.save(new AppUser(name, name + "@example.com")).getId();
	}
}
