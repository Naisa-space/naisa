package com.naisa.domain.report.repository;

import java.time.LocalDateTime;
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
