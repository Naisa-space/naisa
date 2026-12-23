package com.naisa.domain.project.repository;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.project.domain.MoveProject;

@Mapper
public interface MoveProjectRepository {

	@Select("SELECT id FROM move_project WHERE owner_id = #{userId} AND deleted_at IS NULL ORDER BY id FOR UPDATE")
	List<Long> lockOwnedForWithdrawal(Long userId);

	@Insert("""
		INSERT INTO move_project
			(owner_id, name, move_date, address, create_key, head_seq, created_at, updated_at)
		VALUES
			(#{ownerId}, #{name}, #{moveDate}, #{address}, #{createKey}, #{headSeq}, #{createdAt}, #{updatedAt})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "id")
	int insert(MoveProject project);

	@Select("""
		SELECT id, owner_id, name, move_date, address, create_key, head_seq, created_at, deleted_at, updated_at
		FROM move_project
		WHERE owner_id = #{ownerId} AND create_key = #{createKey}
		""")
	Optional<MoveProject> findByOwnerIdAndCreateKey(@Param("ownerId") Long ownerId,
		@Param("createKey") String createKey);

	@Select("""
		<script>
		SELECT p.id,
		       p.owner_id,
		       owner.display_name AS owner_display_name,
		       p.name,
		       p.move_date,
		       p.address,
		       CASE WHEN p.owner_id = #{userId} THEN 'OWNER' ELSE pm.role END AS role,
		       (SELECT COUNT(*) FROM project_member members WHERE members.project_id = p.id) AS participant_count,
		       p.created_at,
		       p.updated_at
		FROM move_project p
		JOIN app_user owner ON owner.id = p.owner_id
		LEFT JOIN project_member pm ON pm.project_id = p.id AND pm.user_id = #{userId}
		WHERE p.deleted_at IS NULL
		  AND (p.owner_id = #{userId} OR pm.user_id IS NOT NULL)
		ORDER BY COALESCE(p.updated_at, p.created_at) DESC, p.id DESC
		LIMIT #{size} OFFSET #{offset}
		</script>
		""")
	List<ProjectDetails> findAccessibleProjects(@Param("userId") Long userId,
		@Param("size") int size, @Param("offset") long offset);

	@Select("""
		SELECT COUNT(DISTINCT p.id)
		FROM move_project p
		LEFT JOIN project_member pm ON pm.project_id = p.id AND pm.user_id = #{userId}
		WHERE p.deleted_at IS NULL
		  AND (p.owner_id = #{userId} OR pm.user_id IS NOT NULL)
		""")
	long countAccessibleProjects(@Param("userId") Long userId);

	@Select("""
		SELECT p.id,
		       p.owner_id,
		       owner.display_name AS owner_display_name,
		       p.name,
		       p.move_date,
		       p.address,
		       CASE WHEN p.owner_id = #{userId} THEN 'OWNER' ELSE pm.role END AS role,
		       (SELECT COUNT(*) FROM project_member members WHERE members.project_id = p.id) AS participant_count,
		       p.created_at,
		       p.updated_at
		FROM move_project p
		JOIN app_user owner ON owner.id = p.owner_id
		LEFT JOIN project_member pm ON pm.project_id = p.id AND pm.user_id = #{userId}
		WHERE p.id = #{projectId}
		  AND p.deleted_at IS NULL
		  AND (p.owner_id = #{userId} OR pm.user_id IS NOT NULL)
		""")
	Optional<ProjectDetails> findAccessibleProject(@Param("projectId") Long projectId,
		@Param("userId") Long userId);

	@Select("""
		SELECT p.id,
		       p.owner_id,
		       owner.display_name AS owner_display_name,
		       p.name,
		       p.move_date,
		       p.address,
		       'OWNER' AS role,
		       (SELECT COUNT(*) FROM project_member members WHERE members.project_id = p.id) AS participant_count,
		       p.created_at,
		       p.updated_at
		FROM move_project p
		JOIN app_user owner ON owner.id = p.owner_id
		WHERE p.id = #{projectId} AND p.deleted_at IS NULL
		""")
	Optional<ProjectDetails> findProject(@Param("projectId") Long projectId);

	@Select("SELECT id FROM move_project WHERE id = #{projectId} AND deleted_at IS NULL FOR UPDATE")
	Optional<Long> lockActiveProject(@Param("projectId") Long projectId);

	@Update("""
		UPDATE move_project
		SET name = #{name}, move_date = #{moveDate}, address = #{address}, updated_at = #{updatedAt}
		WHERE id = #{projectId} AND owner_id = #{ownerId} AND deleted_at IS NULL
		""")
	int updateOwnedProject(@Param("projectId") Long projectId, @Param("ownerId") Long ownerId,
		@Param("name") String name, @Param("moveDate") java.time.LocalDate moveDate,
		@Param("address") String address,
		@Param("updatedAt") java.time.LocalDateTime updatedAt);

	@Update("""
		UPDATE move_project
		SET deleted_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP
		WHERE id = #{projectId} AND owner_id = #{ownerId} AND deleted_at IS NULL
		""")
	int softDeleteOwnedProject(@Param("projectId") Long projectId, @Param("ownerId") Long ownerId);

	@Select("SELECT COUNT(*) FROM move_project")
	long count();

	@Delete("DELETE FROM move_project")
	int deleteAll();
}
