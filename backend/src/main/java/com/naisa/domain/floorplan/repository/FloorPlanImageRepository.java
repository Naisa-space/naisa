package com.naisa.domain.floorplan.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.floorplan.domain.StoredPlanImage;

/** 평면도 이미지(floor_plan_image)와 그 파일(file_asset) */
@Mapper
public interface FloorPlanImageRepository {

	@Select("""
		SELECT i.image_id, f.storage_type, f.object_key, f.mime_type, f.size_bytes, f.file_hash, i.width, i.height
		FROM floor_plan_image i
		JOIN file_asset f ON f.id = i.file_asset_id
		WHERE i.project_id = #{projectId} AND i.image_id = #{imageId}
		""")
	Optional<StoredPlanImage> find(@Param("projectId") Long projectId, @Param("imageId") String imageId);

	@Insert("""
		INSERT INTO file_asset (storage_type, object_key, mime_type, size_bytes, file_hash, created_at)
		VALUES (#{file.storageType}, #{file.objectKey}, #{file.mimeType}, #{file.sizeBytes}, #{file.fileHash},
			#{file.createdAt})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "file.id", keyColumn = "id")
	int insertFile(@Param("file") NewFile file);

	@Insert("""
		INSERT INTO floor_plan_image (project_id, image_id, file_asset_id, width, height, uploaded_by, created_at)
		VALUES (#{projectId}, #{imageId}, #{fileId}, #{width}, #{height}, #{uploadedBy}, #{createdAt})
		""")
	int insertImage(@Param("projectId") Long projectId, @Param("imageId") String imageId, @Param("fileId") Long fileId,
		@Param("width") int width, @Param("height") int height, @Param("uploadedBy") Long uploadedBy,
		@Param("createdAt") LocalDateTime createdAt);

	/** 정리 후보: 이 시각보다 먼저 올린 이미지 */
	@Select("""
		SELECT i.project_id, i.image_id, i.file_asset_id, f.storage_type, f.object_key
		FROM floor_plan_image i
		JOIN file_asset f ON f.id = i.file_asset_id
		WHERE i.created_at < #{cutoff}
		ORDER BY i.project_id
		""")
	List<CleanupCandidate> findCreatedBefore(@Param("cutoff") LocalDateTime cutoff);

	/** 같은 이미지를 다시 올리면 정리 유예를 다시 센다. 그사이 정리됐으면 0이다. */
	@Update("""
		UPDATE floor_plan_image SET created_at = #{now}
		WHERE project_id = #{projectId} AND image_id = #{imageId}
		""")
	int touch(@Param("projectId") Long projectId, @Param("imageId") String imageId, @Param("now") LocalDateTime now);

	/**
	 * 후보로 고른 그 행만 지운다. 고른 뒤에 다시 올렸거나(created_at) 지우고 같은 ID로 새로 올린(file_asset_id)
	 * 이미지는 지우지 않는다.
	 */
	@Delete("""
		DELETE FROM floor_plan_image
		WHERE project_id = #{image.projectId} AND image_id = #{image.imageId}
			AND file_asset_id = #{image.fileAssetId} AND created_at < #{cutoff}
		""")
	int deleteImage(@Param("image") CleanupCandidate image, @Param("cutoff") LocalDateTime cutoff);

	@Delete("DELETE FROM file_asset WHERE id = #{id}")
	int deleteFile(@Param("id") Long id);

	@Delete("DELETE FROM floor_plan_image")
	int deleteAllImages();

	@Delete("DELETE FROM file_asset")
	int deleteAllFiles();

	record CleanupCandidate(Long projectId, String imageId, Long fileAssetId, String storageType, String objectKey) {
	}

	/** 새 파일 정보. 넣은 뒤 {@code id}가 채워진다. */
	class NewFile {
		public Long id;
		public final String storageType;
		public final String objectKey;
		public final String mimeType;
		public final long sizeBytes;
		public final byte[] fileHash;
		public final LocalDateTime createdAt;

		public NewFile(String storageType, String objectKey, String mimeType, long sizeBytes, byte[] fileHash,
			LocalDateTime createdAt) {
			this.storageType = storageType;
			this.objectKey = objectKey;
			this.mimeType = mimeType;
			this.sizeBytes = sizeBytes;
			this.fileHash = fileHash;
			this.createdAt = createdAt;
		}
	}
}
