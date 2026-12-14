package com.naisa.domain.share.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.share.domain.LayoutShare;

@Mapper
public interface LayoutShareRepository {

	@Insert("""
		INSERT INTO share_link
			(project_id, version_id, created_by, token_hash, expires_at, revoked_at, created_at)
		VALUES (#{row.projectId}, #{row.versionId}, #{row.createdBy}, #{row.tokenHash},
			#{row.expiresAt}, NULL, #{row.createdAt})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "row.id", keyColumn = "id")
	int insert(@Param("row") NewShare row);

	@Select("""
		SELECT id, project_id, version_id, created_by, token_hash, expires_at, revoked_at, created_at
		FROM share_link WHERE id = #{id} AND project_id = #{projectId}
		""")
	Optional<LayoutShare> find(@Param("projectId") Long projectId, @Param("id") Long id);

	@Select("""
		SELECT id, project_id, version_id, created_by, token_hash, expires_at, revoked_at, created_at
		FROM share_link WHERE token_hash = #{tokenHash}
		""")
	Optional<LayoutShare> findByTokenHash(@Param("tokenHash") String tokenHash);

	@Select("""
		SELECT id, project_id, version_id, created_by, token_hash, expires_at, revoked_at, created_at
		FROM share_link WHERE project_id = #{projectId}
		ORDER BY id DESC LIMIT 1
		""")
	Optional<LayoutShare> findLatest(@Param("projectId") Long projectId);

	@Select("""
		SELECT id, project_id, version_id, created_by, token_hash, expires_at, revoked_at, created_at
		FROM share_link
		WHERE project_id = #{projectId} AND revoked_at IS NULL AND expires_at > #{now}
		ORDER BY id DESC LIMIT 1
		""")
	Optional<LayoutShare> findActive(@Param("projectId") Long projectId, @Param("now") LocalDateTime now);

	@Update("""
		UPDATE share_link SET revoked_at = #{revokedAt}
		WHERE project_id = #{projectId} AND revoked_at IS NULL
		""")
	int revokeAll(@Param("projectId") Long projectId, @Param("revokedAt") LocalDateTime revokedAt);

	class NewShare {
		public Long id;
		public final Long projectId;
		public final Long versionId;
		public final Long createdBy;
		public final String tokenHash;
		public final LocalDateTime expiresAt;
		public final LocalDateTime createdAt;

		public NewShare(Long projectId, Long versionId, Long createdBy, String tokenHash,
			LocalDateTime expiresAt, LocalDateTime createdAt) {
			this.projectId = projectId;
			this.versionId = versionId;
			this.createdBy = createdBy;
			this.tokenHash = tokenHash;
			this.expiresAt = expiresAt;
			this.createdAt = createdAt;
		}
	}
}
