package com.naisa.domain.partner.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.partner.domain.PartnerDocument;
import com.naisa.domain.partner.domain.PartnerDocumentType;

/** 업체 증빙(partner_document)과 그 파일(file_asset). 항상 업체 ID를 조건에 넣어 다른 업체 파일을 찾지 못하게 한다. */
@Mapper
public interface PartnerDocumentRepository {

	String SELECT = """
		SELECT d.id, d.company_id, d.document_type, d.original_name, f.mime_type, f.size_bytes,
		       f.storage_type, f.object_key, d.created_at
		FROM partner_document d
		JOIN file_asset f ON f.id = d.file_asset_id
		""";

	@Insert("""
		INSERT INTO file_asset (storage_type, object_key, mime_type, size_bytes, file_hash, created_at)
		VALUES (#{file.storageType}, #{file.objectKey}, #{file.mimeType}, #{file.sizeBytes}, #{file.fileHash},
			#{file.createdAt})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "file.id", keyColumn = "id")
	int insertFile(@Param("file") NewFile file);

	@Insert("""
		INSERT INTO partner_document (company_id, document_type, file_asset_id, original_name, uploaded_by, created_at)
		VALUES (#{doc.companyId}, #{doc.documentType}, #{doc.fileId}, #{doc.originalName}, #{doc.uploadedBy},
			#{doc.createdAt})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "doc.id", keyColumn = "id")
	int insertDocument(@Param("doc") NewDocument document);

	@Select(SELECT + " WHERE d.company_id = #{companyId} AND d.deleted_at IS NULL ORDER BY d.id")
	List<PartnerDocument> findActive(Long companyId);

	@Select(SELECT + " WHERE d.company_id = #{companyId} AND d.id = #{documentId} AND d.deleted_at IS NULL")
	Optional<PartnerDocument> find(@Param("companyId") Long companyId, @Param("documentId") Long documentId);

	@Select("""
		SELECT COUNT(*) FROM partner_document
		WHERE company_id = #{companyId} AND deleted_at IS NULL
		""")
	int countActive(Long companyId);

	@Select("""
		SELECT COUNT(*) FROM partner_document
		WHERE company_id = #{companyId} AND document_type = #{type} AND deleted_at IS NULL
		""")
	int countActiveByType(@Param("companyId") Long companyId, @Param("type") PartnerDocumentType type);

	@Update("""
		UPDATE partner_document SET deleted_at = #{now}
		WHERE company_id = #{companyId} AND id = #{documentId} AND deleted_at IS NULL
		""")
	int softDelete(@Param("companyId") Long companyId, @Param("documentId") Long documentId,
		@Param("now") LocalDateTime now);

	/** INSERT 뒤 MyBatis가 id를 채우는 행 */
	final class NewFile {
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

	final class NewDocument {
		public Long id;
		public final Long companyId;
		public final PartnerDocumentType documentType;
		public final Long fileId;
		public final String originalName;
		public final Long uploadedBy;
		public final LocalDateTime createdAt;

		public NewDocument(Long companyId, PartnerDocumentType documentType, Long fileId, String originalName,
			Long uploadedBy, LocalDateTime createdAt) {
			this.companyId = companyId;
			this.documentType = documentType;
			this.fileId = fileId;
			this.originalName = originalName;
			this.uploadedBy = uploadedBy;
			this.createdAt = createdAt;
		}
	}
}
