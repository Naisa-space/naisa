package com.naisa.domain.member.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.member.domain.InviteLink;
import com.naisa.domain.project.domain.ProjectRole;

@Mapper
public interface InviteLinkRepository {

	@Select("""
		SELECT project_id, code, role, password_hash, updated_at
		FROM project_invite_link
		WHERE project_id = #{projectId}
		""")
	Optional<InviteLink> find(@Param("projectId") Long projectId);

	/** 삭제한 프로젝트의 링크는 찾지 않는다. */
	@Select("""
		SELECT l.project_id, l.code, l.role, l.password_hash, l.updated_at
		FROM project_invite_link l
		JOIN move_project p ON p.id = l.project_id AND p.deleted_at IS NULL
		WHERE l.code = #{code}
		""")
	Optional<InviteLink> findByCode(@Param("code") String code);

	@Insert("""
		INSERT INTO project_invite_link (project_id, code, role, password_hash, created_by, created_at, updated_at)
		VALUES (#{projectId}, #{code}, #{role}, #{passwordHash}, #{createdBy}, #{now}, #{now})
		""")
	int insert(@Param("projectId") Long projectId, @Param("code") String code, @Param("role") ProjectRole role,
		@Param("passwordHash") String passwordHash, @Param("createdBy") Long createdBy,
		@Param("now") LocalDateTime now);

	@Update("""
		UPDATE project_invite_link
		SET role = #{role}, password_hash = #{passwordHash}, updated_at = #{now}
		WHERE project_id = #{projectId}
		""")
	int update(@Param("projectId") Long projectId, @Param("role") ProjectRole role,
		@Param("passwordHash") String passwordHash, @Param("now") LocalDateTime now);

	@Update("UPDATE project_invite_link SET code = #{code}, updated_at = #{now} WHERE project_id = #{projectId}")
	int updateCode(@Param("projectId") Long projectId, @Param("code") String code, @Param("now") LocalDateTime now);

	@Delete("DELETE FROM project_invite_link WHERE project_id = #{projectId}")
	int delete(@Param("projectId") Long projectId);

	@Delete("DELETE FROM project_invite_link")
	int deleteAll();
}
