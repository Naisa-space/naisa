package com.naisa.domain.operation.repository;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.naisa.domain.admin.service.AdminPeriod;
import com.naisa.domain.operation.service.CompanyOperationStats;
import com.naisa.domain.operation.service.OperationStats.Counts;

/**
 * 운영 통계. 값을 따로 저장하지 않고 원본에서 바로 센다. 업체별과 전체가 같은 조건을 쓰도록 조건을 한 번만 적는다.
 * 관리자 목록(AdminQuoteRepository·AdminMatchRepository·ServiceReportRepository)의 기간 기준과 같아야 한다.
 */
@Mapper
public interface OperationStatsRepository {

	String OFFERS = "SELECT COUNT(*) FROM quote_offer o WHERE o.submitted_at >= #{period.start} AND o.submitted_at < #{period.end}";

	String MATCHES = "SELECT COUNT(*) FROM moving_match m JOIN quote_offer o ON o.id = m.offer_id WHERE ";
	String CONFIRMED = MATCHES + "m.confirmed_at >= #{period.start} AND m.confirmed_at < #{period.end}";
	String COMPLETED = MATCHES + "m.completed_at >= #{period.start} AND m.completed_at < #{period.end}";
	String CANCELLED = MATCHES + "m.state = 'CANCELLED' AND m.closed_at >= #{period.start} AND m.closed_at < #{period.end}";

	String REPORTS = "SELECT COUNT(*) FROM service_report s WHERE ";
	String RECEIVED = REPORTS + "s.created_at >= #{period.start} AND s.created_at < #{period.end}";
	String HANDLED = REPORTS + "s.handled_at >= #{period.start} AND s.handled_at < #{period.end}";

	/** {@link Counts}의 항목 순서와 같아야 한다. */
	@Select("SELECT (SELECT COUNT(*) FROM quote_request r WHERE r.published_at >= #{period.start} AND r.published_at < #{period.end})"
		+ " AS requests_published, (" + OFFERS + ") AS offers_submitted, (" + CONFIRMED + ") AS matches_confirmed, ("
		+ COMPLETED + ") AS matches_completed, (" + CANCELLED + ") AS matches_cancelled, (" + RECEIVED
		+ ") AS reports_received, (" + HANDLED + ") AS reports_handled")
	Counts count(@Param("period") AdminPeriod period);

	@Select("SELECT COUNT(*) FROM service_report WHERE status = 'RECEIVED'")
	long countOpenReports();

	String OF_COMPANY = " AND o.company_id = c.id) AS ";
	String ON_COMPANY = " AND s.target_type = 'COMPANY' AND s.target_id = c.id) AS ";

	/** 승인된 업체 전체. 기간에 활동이 없는 업체도 0으로 나온다. 견적을 많이 낸 순, 같으면 먼저 등록한 순 */
	@Select("SELECT c.id, c.name, (" + OFFERS + OF_COMPANY + "offers_submitted, (" + CONFIRMED + OF_COMPANY
		+ "matches_confirmed, (" + COMPLETED + OF_COMPANY + "matches_completed, (" + CANCELLED + OF_COMPANY
		+ "matches_cancelled, (" + RECEIVED + ON_COMPANY + "reports_received, (" + HANDLED + ON_COMPANY
		+ "reports_handled FROM moving_company c WHERE " + COMPANIES
		+ " ORDER BY offers_submitted DESC, c.id LIMIT #{size} OFFSET #{offset}")
	List<CompanyOperationStats> countByCompany(@Param("period") AdminPeriod period, @Param("q") String q,
		@Param("size") int size, @Param("offset") long offset);

	String COMPANIES = "c.approval_status = 'APPROVED' AND (#{q} = '' OR c.name LIKE CONCAT('%', #{q}, '%'))";

	@Select("SELECT COUNT(*) FROM moving_company c WHERE " + COMPANIES)
	long countCompanies(@Param("q") String q);
}
