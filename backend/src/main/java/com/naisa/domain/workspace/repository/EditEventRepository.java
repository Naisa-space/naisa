package com.naisa.domain.workspace.repository;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface EditEventRepository {

	@Select("SELECT COUNT(*) > 0 FROM edit_event WHERE project_id = #{projectId} AND command_id = #{commandId}")
	boolean exists(@Param("projectId") Long projectId, @Param("commandId") String commandId);

	@Insert("""
		INSERT INTO edit_event (project_id, seq, command_id, actor_id, delta, created_at)
		VALUES (#{projectId}, #{seq}, #{commandId}, #{actorId}, #{delta}, CURRENT_TIMESTAMP(3))
		""")
	int insert(@Param("projectId") Long projectId, @Param("seq") long seq, @Param("commandId") String commandId,
		@Param("actorId") Long actorId, @Param("delta") String delta);

	@Delete("DELETE FROM edit_event WHERE project_id = #{projectId} AND seq <= #{seq}")
	int deleteThrough(@Param("projectId") Long projectId, @Param("seq") long seq);

	@Select("SELECT COUNT(*) FROM edit_event WHERE project_id = #{projectId}")
	long count(@Param("projectId") Long projectId);

	@Delete("DELETE FROM edit_event")
	int deleteAll();
}
