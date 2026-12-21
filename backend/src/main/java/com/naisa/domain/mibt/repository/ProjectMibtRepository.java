package com.naisa.domain.mibt.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ProjectMibtRepository {
	@Select("SELECT result_id FROM project_mibt_preference WHERE project_id = #{projectId}")
	Optional<Long> findResultId(Long projectId);

	@Update("""
		UPDATE project_mibt_preference SET result_id = #{resultId}, applied_by = #{userId}, applied_at = #{now}
		WHERE project_id = #{projectId}
		""")
	int update(@Param("projectId") Long projectId, @Param("resultId") Long resultId,
		@Param("userId") Long userId, @Param("now") LocalDateTime now);

	@Insert("""
		INSERT INTO project_mibt_preference (project_id, result_id, applied_by, applied_at)
		VALUES (#{projectId}, #{resultId}, #{userId}, #{now})
		""")
	int insert(@Param("projectId") Long projectId, @Param("resultId") Long resultId,
		@Param("userId") Long userId, @Param("now") LocalDateTime now);
}
