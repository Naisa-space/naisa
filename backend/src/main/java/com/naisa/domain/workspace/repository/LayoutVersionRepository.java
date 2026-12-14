package com.naisa.domain.workspace.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.naisa.domain.workspace.domain.LayoutVersion;

/** 워크스페이스 버전(layout_version). 같은 프로젝트의 버전은 workspace_document 행을 잠근 뒤에 만든다. */
@Mapper
public interface LayoutVersionRepository {

	String SUMMARY = """
		SELECT v.id, v.version_no, v.name, v.through_seq, v.page_count, v.saved_by, u.display_name, v.created_at
		FROM layout_version v
		JOIN app_user u ON u.id = v.saved_by
		""";

	/** 최근 버전부터 */
	@Select(SUMMARY + " WHERE v.project_id = #{projectId} ORDER BY v.version_no DESC")
	List<LayoutVersion> findAll(@Param("projectId") Long projectId);

	@Select(SUMMARY + " WHERE v.project_id = #{projectId} ORDER BY v.version_no DESC LIMIT 1")
	Optional<LayoutVersion> findLatest(@Param("projectId") Long projectId);

	@Select(SUMMARY + " WHERE v.project_id = #{projectId} AND v.id = #{id}")
	Optional<LayoutVersion> find(@Param("projectId") Long projectId, @Param("id") Long id);

	@Select("SELECT pages FROM layout_version WHERE project_id = #{projectId} AND id = #{id}")
	Optional<String> findPages(@Param("projectId") Long projectId, @Param("id") Long id);

	/** 평면도 이미지 정리에서 버전이 가리키는 이미지를 찾을 때 쓴다. */
	@Select("SELECT pages FROM layout_version WHERE project_id = #{projectId}")
	List<String> findAllPages(@Param("projectId") Long projectId);

	@Select("SELECT id FROM layout_version WHERE project_id = #{projectId} AND id = #{id} FOR UPDATE")
	Optional<Long> lockForSharing(@Param("projectId") Long projectId, @Param("id") Long id);

	@Select(SUMMARY + """
		JOIN move_project p ON p.id = v.project_id
		WHERE v.project_id = #{projectId} AND v.id = #{id} AND p.deleted_at IS NULL
		""")
	Optional<LayoutVersion> findShareVersion(@Param("projectId") Long projectId, @Param("id") Long id);

	@Select("""
		SELECT v.pages FROM layout_version v
		JOIN move_project p ON p.id = v.project_id
		WHERE v.project_id = #{projectId} AND v.id = #{id} AND p.deleted_at IS NULL
		""")
	Optional<String> findSharePages(@Param("projectId") Long projectId, @Param("id") Long id);

	@Select("SELECT COALESCE(MAX(version_no), 0) FROM layout_version WHERE project_id = #{projectId}")
	int findLastNo(@Param("projectId") Long projectId);

	@Select("SELECT COUNT(*) FROM layout_version WHERE project_id = #{projectId} AND name IS NOT NULL")
	int countNamed(@Param("projectId") Long projectId);

	@Insert("""
		INSERT INTO layout_version
			(project_id, version_no, name, through_seq, saved_by, page_count, pages, created_at)
		VALUES (#{row.projectId}, #{row.versionNo}, #{row.name}, #{row.throughSeq}, #{row.savedBy},
			#{row.pageCount}, #{row.pages}, #{row.createdAt})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "row.id", keyColumn = "id")
	int insert(@Param("row") NewVersion row);

	/** 남길 자동 버전 중 가장 오래된 것의 번호. 자동 버전이 {@code kept}개보다 적으면 없다. */
	@Select("""
		SELECT version_no FROM layout_version
		WHERE project_id = #{projectId} AND name IS NULL
		  AND NOT EXISTS (
			SELECT 1 FROM share_link s
			WHERE s.project_id = layout_version.project_id AND s.version_id = layout_version.id
		  )
		ORDER BY version_no DESC
		LIMIT 1 OFFSET #{offset}
		""")
	Optional<Integer> findAutoNoAt(@Param("projectId") Long projectId, @Param("offset") int offset);

	@Delete("""
		DELETE FROM layout_version
		WHERE project_id = #{projectId} AND name IS NULL AND version_no < #{versionNo}
		  AND NOT EXISTS (
			SELECT 1 FROM share_link s
			WHERE s.project_id = layout_version.project_id AND s.version_id = layout_version.id
		  )
		""")
	int deleteAutoBefore(@Param("projectId") Long projectId, @Param("versionNo") int versionNo);

	@Delete("DELETE FROM layout_version")
	int deleteAll();

	/** 새 버전. 넣은 뒤 {@code id}가 채워진다. */
	class NewVersion {
		public Long id;
		public final Long projectId;
		public final int versionNo;
		public final String name;
		public final long throughSeq;
		public final Long savedBy;
		public final int pageCount;
		public final String pages;
		public final LocalDateTime createdAt;

		public NewVersion(Long projectId, int versionNo, String name, long throughSeq, Long savedBy, int pageCount,
			String pages, LocalDateTime createdAt) {
			this.projectId = projectId;
			this.versionNo = versionNo;
			this.name = name;
			this.throughSeq = throughSeq;
			this.savedBy = savedBy;
			this.pageCount = pageCount;
			this.pages = pages;
			this.createdAt = createdAt;
		}
	}
}
