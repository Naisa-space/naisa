package com.naisa.domain.workspace.repository;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface EditEventRepository {

	@Select("SELECT COUNT(*) > 0 FROM edit_event WHERE project_id = #{projectId} AND command_id = #{commandId}")
	boolean exists(@Param("projectId") Long projectId, @Param("commandId") String commandId);

	@Insert("""
		INSERT INTO edit_event (project_id, seq, command_id, actor_id, delta, created_at)
		VALUES (#{projectId}, #{seq}, #{commandId}, #{actorId}, #{delta}, #{createdAt})
		""")
	int insert(@Param("projectId") Long projectId, @Param("seq") long seq, @Param("commandId") String commandId,
		@Param("actorId") Long actorId, @Param("delta") String delta, @Param("createdAt") LocalDateTime createdAt);

	@Update("UPDATE edit_event SET delta = NULL WHERE project_id = #{projectId} AND seq = #{seq}")
	int clearDelta(@Param("projectId") Long projectId, @Param("seq") long seq);

	@Delete("DELETE FROM edit_event WHERE created_at < #{time}")
	int deleteBefore(@Param("time") LocalDateTime time);

	@Select("SELECT COUNT(*) FROM edit_event WHERE project_id = #{projectId}")
	long count(@Param("projectId") Long projectId);

	@Delete("DELETE FROM edit_event")
	int deleteAll();
}
