package com.naisa.domain.admin.repository;

import java.util.List;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.naisa.domain.admin.domain.AdminAuditLog;

/** 관리자 감사 로그. 추가와 조회만 있다. */
@Mapper
public interface AdminAuditLogRepository {

	@Insert("""
		INSERT INTO admin_audit_log (admin_id, action, target_type, target_id, target_user_id,
			before_state, after_state, before_role, after_role, reason, created_at)
		VALUES (#{log.adminId}, #{log.action}, #{log.targetType}, #{log.targetId}, #{log.targetUserId},
			#{log.beforeState}, #{log.afterState}, #{log.beforeRole}, #{log.afterRole}, #{log.reason}, #{log.createdAt})
		""")
	int insert(@Param("log") AdminAuditLog log);

	String WHERE = """
		<where>
		  <if test="targetType != null">target_type = #{targetType}</if>
		  <if test="targetId != null">AND target_id = #{targetId}</if>
		</where>
		""";

	/** 최근 작업부터 */
	@Select("<script>SELECT id, admin_id, action, target_type, target_id, target_user_id, before_state, after_state,"
		+ " before_role, after_role, reason, created_at FROM admin_audit_log " + WHERE
		+ " ORDER BY id DESC LIMIT #{size} OFFSET #{offset}</script>")
	List<AdminAuditLog> find(@Param("targetType") String targetType, @Param("targetId") Long targetId,
		@Param("size") int size, @Param("offset") long offset);

	@Select("<script>SELECT COUNT(*) FROM admin_audit_log " + WHERE + "</script>")
	long count(@Param("targetType") String targetType, @Param("targetId") Long targetId);
}
