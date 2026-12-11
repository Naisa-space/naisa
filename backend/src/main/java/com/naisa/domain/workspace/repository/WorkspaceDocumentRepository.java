package com.naisa.domain.workspace.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface WorkspaceDocumentRepository {

	/** 두 사람이 처음 열어도 먼저 만든 문서 하나만 남는다. */
	@Insert("""
		INSERT IGNORE INTO workspace_document (project_id, seq, pages, updated_at)
		VALUES (#{projectId}, 0, #{pages}, #{updatedAt})
		""")
	int insertIfAbsent(@Param("projectId") Long projectId, @Param("pages") String pages,
		@Param("updatedAt") LocalDateTime updatedAt);

	@Select("SELECT seq, pages FROM workspace_document WHERE project_id = #{projectId}")
	Optional<StoredDocument> find(@Param("projectId") Long projectId);

	@Select("SELECT seq, pages FROM workspace_document WHERE project_id = #{projectId} FOR UPDATE")
	Optional<StoredDocument> findForUpdate(@Param("projectId") Long projectId);

	@Update("""
		UPDATE workspace_document
		SET seq = #{seq}, pages = #{pages}, updated_at = #{updatedAt}
		WHERE project_id = #{projectId}
		""")
	int update(@Param("projectId") Long projectId, @Param("seq") long seq, @Param("pages") String pages,
		@Param("updatedAt") LocalDateTime updatedAt);

	@Delete("DELETE FROM workspace_document")
	int deleteAll();

	record StoredDocument(long seq, String pages) {
	}
}
