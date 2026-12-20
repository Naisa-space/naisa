package com.naisa.domain.report.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.report.domain.ReportReason;
import com.naisa.domain.report.domain.ReportStatus;
import com.naisa.domain.report.domain.ReportTargetType;
import com.naisa.domain.report.domain.ServiceReport;
import com.naisa.domain.report.service.AdminReportService.Filter;
import com.naisa.domain.report.service.AdminReportSummary;

/** 신고. 처리는 접수 상태를 조건으로 걸어 한 번만 바뀐다. */
@Mapper
public interface ServiceReportRepository {

	/** {@link ServiceReport}의 항목 순서와 같아야 한다. */
	String SELECT = "SELECT id, reporter_id, target_type, target_id, target_user_id, match_id, target_snapshot, reason, "
		+ "detail, status, handled_by, handle_reason, handled_at, created_at FROM service_report ";

	/** 같은 회원이 같은 대상에 낸 신고가 아직 접수 상태면 UK(open_key)에 걸린다. */
	@Insert("""
		INSERT INTO service_report (reporter_id, target_type, target_id, target_user_id, match_id, target_snapshot,
			reason, detail, created_at)
		VALUES (#{row.reporterId}, #{row.targetType}, #{row.targetId}, #{row.targetUserId}, #{row.matchId},
			#{row.targetSnapshot}, #{row.reason}, #{row.detail}, #{row.now})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "row.id", keyColumn = "id")
	int insert(@Param("row") NewReport row);

	@Select(SELECT + "WHERE id = #{id}")
	Optional<ServiceReport> findById(Long id);

	@Select(SELECT + "WHERE id = #{id} FOR UPDATE")
	Optional<ServiceReport> lock(Long id);

	@Update("""
		UPDATE service_report SET status = #{status}, handled_by = #{adminId}, handle_reason = #{reason}, handled_at = #{now}
		WHERE id = #{id} AND status = 'RECEIVED'
		""")
	int handle(@Param("id") Long id, @Param("status") ReportStatus status, @Param("adminId") Long adminId,
		@Param("reason") String reason, @Param("now") LocalDateTime now);

	/** 리뷰 신고의 업체는 지금 남아 있는 리뷰에서 찾는다. */
	String FROM = """
		FROM service_report s
		LEFT JOIN company_review v ON s.target_type = 'REVIEW' AND v.id = s.target_id
		LEFT JOIN moving_company c ON c.id = CASE WHEN s.target_type = 'COMPANY' THEN s.target_id ELSE v.company_id END
		""";

	String BASIS = "<choose><when test=\"filter.basis.name() == 'HANDLED'\">s.handled_at</when>"
		+ "<otherwise>s.created_at</otherwise></choose>";

	String WHERE = "WHERE " + BASIS + " IS NOT NULL "
		+ "<if test=\"filter.period.start != null\">AND " + BASIS + " &gt;= #{filter.period.start}</if> "
		+ "<if test=\"filter.period.end != null\">AND " + BASIS + " &lt; #{filter.period.end}</if> " + """
		<if test="filter.status != null">AND s.status = #{filter.status}</if>
		<if test="filter.targetType != null">AND s.target_type = #{filter.targetType}</if>
		<if test="filter.targetId != null">AND s.target_id = #{filter.targetId}</if>
		""";

	/** 최근 접수 순. {@link AdminReportSummary}의 항목 순서와 같아야 한다. */
	@Select("<script>SELECT s.id, s.target_type, s.target_id, c.name AS company_name, s.reason, s.status, s.created_at, "
		+ "s.handled_at " + FROM + WHERE + "ORDER BY s.id DESC LIMIT #{size} OFFSET #{offset}</script>")
	List<AdminReportSummary> findAll(@Param("filter") Filter filter, @Param("size") int size, @Param("offset") long offset);

	@Select("<script>SELECT COUNT(*) FROM service_report s " + WHERE + "</script>")
	long count(@Param("filter") Filter filter);

	/** 새 신고. 넣은 뒤 {@code id}가 채워진다. */
	final class NewReport {
		public Long id;
		public Long reporterId;
		public ReportTargetType targetType;
		public Long targetId;
		public Long targetUserId;
		public Long matchId;
		public String targetSnapshot;
		public ReportReason reason;
		public String detail;
		public LocalDateTime now;
	}
}
