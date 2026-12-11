package com.naisa.domain.member.repository;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 초대 비밀번호를 시도한 횟수와 잠금. 사람마다 한 줄이다. */
@Mapper
public interface InviteAttemptRepository {

	/** 줄이 이미 있으면 키 중복으로 실패한다. */
	@Insert("""
		INSERT INTO project_invite_attempt (project_id, user_id, failures, locked_until, updated_at)
		VALUES (#{projectId}, #{userId}, 0, NULL, #{now})
		""")
	int insert(@Param("projectId") Long projectId, @Param("userId") Long userId, @Param("now") LocalDateTime now);

	/** 같은 사람의 시도를 한 줄씩 차례로 세도록 잠근다. */
	@Select("""
		SELECT failures, locked_until, updated_at FROM project_invite_attempt
		WHERE project_id = #{projectId} AND user_id = #{userId}
		FOR UPDATE
		""")
	Attempt findForUpdate(@Param("projectId") Long projectId, @Param("userId") Long userId);

	@Update("""
		UPDATE project_invite_attempt
		SET failures = #{failures}, locked_until = #{lockedUntil}, updated_at = #{now}
		WHERE project_id = #{projectId} AND user_id = #{userId}
		""")
	int update(@Param("projectId") Long projectId, @Param("userId") Long userId, @Param("failures") int failures,
		@Param("lockedUntil") LocalDateTime lockedUntil, @Param("now") LocalDateTime now);

	@Delete("DELETE FROM project_invite_attempt WHERE project_id = #{projectId} AND user_id = #{userId}")
	int delete(@Param("projectId") Long projectId, @Param("userId") Long userId);

	@Delete("DELETE FROM project_invite_attempt WHERE project_id = #{projectId}")
	int deleteByProject(@Param("projectId") Long projectId);

	record Attempt(int failures, LocalDateTime lockedUntil, LocalDateTime updatedAt) {
	}
}
