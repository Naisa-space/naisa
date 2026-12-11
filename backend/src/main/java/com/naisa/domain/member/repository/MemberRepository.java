package com.naisa.domain.member.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.member.domain.MemberDetails;
import com.naisa.domain.project.domain.ProjectRole;

/** 소유자를 뺀 참여자(project_member). 소유자는 move_project.owner_id로만 나타낸다. */
@Mapper
public interface MemberRepository {

	@Select("""
		SELECT pm.user_id, u.display_name, pm.role, pm.joined_at
		FROM project_member pm
		JOIN app_user u ON u.id = pm.user_id
		WHERE pm.project_id = #{projectId}
		ORDER BY pm.joined_at, pm.user_id
		""")
	List<MemberDetails> findAll(@Param("projectId") Long projectId);

	@Insert("""
		INSERT INTO project_member (project_id, user_id, role, joined_at)
		VALUES (#{projectId}, #{userId}, #{role}, #{now})
		""")
	int insert(@Param("projectId") Long projectId, @Param("userId") Long userId, @Param("role") ProjectRole role,
		@Param("now") LocalDateTime now);

	@Update("UPDATE project_member SET role = #{role} WHERE project_id = #{projectId} AND user_id = #{userId}")
	int updateRole(@Param("projectId") Long projectId, @Param("userId") Long userId,
		@Param("role") ProjectRole role);

	@Delete("DELETE FROM project_member WHERE project_id = #{projectId} AND user_id = #{userId}")
	int delete(@Param("projectId") Long projectId, @Param("userId") Long userId);
}
