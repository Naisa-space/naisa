package com.naisa.domain.project.repository;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.naisa.domain.project.domain.ProjectRole;

@Mapper
public interface ProjectMemberRepository {

	@Insert("""
		INSERT INTO project_member (project_id, user_id, role, joined_at)
		VALUES (#{projectId}, #{userId}, #{role}, CURRENT_TIMESTAMP)
		""")
	int insert(@Param("projectId") Long projectId, @Param("userId") Long userId,
		@Param("role") ProjectRole role);

	@Delete("DELETE FROM project_member")
	int deleteAll();
}
