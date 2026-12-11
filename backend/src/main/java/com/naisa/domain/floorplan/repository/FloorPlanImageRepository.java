package com.naisa.domain.floorplan.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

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

	@Delete("DELETE FROM floor_plan_image")
	int deleteAllImages();

	@Delete("DELETE FROM file_asset")
	int deleteAllFiles();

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
