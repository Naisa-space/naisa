package com.naisa.domain.quote.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.naisa.domain.quote.domain.QuoteRequest;

/** 이사 견적 요청. 항상 프로젝트 ID를 조건에 넣어 다른 프로젝트 요청에 닿지 않게 한다. */
@Mapper
public interface QuoteRequestRepository {

	String SELECT = "SELECT * FROM quote_request ";

	@Insert("""
		INSERT INTO quote_request (project_id, created_by, create_key, status, previous_request_id, created_at, updated_at)
		VALUES (#{row.projectId}, #{row.createdBy}, #{row.createKey}, 'DRAFT', #{row.previousRequestId}, #{row.now}, #{row.now})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "row.id", keyColumn = "id")
	int insertDraft(@Param("row") NewRequest row);

	@Select(SELECT + "WHERE project_id = #{projectId} AND id = #{id}")
	Optional<QuoteRequest> find(@Param("projectId") Long projectId, @Param("id") Long id);

	@Select(SELECT + "WHERE project_id = #{projectId} AND id = #{id} FOR UPDATE")
	Optional<QuoteRequest> lock(@Param("projectId") Long projectId, @Param("id") Long id);

	@Select(SELECT + "WHERE project_id = #{projectId} AND create_key = #{createKey}")
	Optional<QuoteRequest> findByCreateKey(@Param("projectId") Long projectId, @Param("createKey") String createKey);

	/** 진행 중(DRAFT·OPEN) 요청. 프로젝트마다 하나만 둔다. */
	@Select(SELECT + "WHERE project_id = #{projectId} AND status IN ('DRAFT', 'OPEN') ORDER BY id DESC")
	List<QuoteRequest> findActive(Long projectId);

	final class NewRequest {
		public Long id;
		public final Long projectId;
		public final Long createdBy;
		public final String createKey;
		public final Long previousRequestId;
		public final LocalDateTime now;

		public NewRequest(Long projectId, Long createdBy, String createKey, Long previousRequestId, LocalDateTime now) {
			this.projectId = projectId;
			this.createdBy = createdBy;
			this.createKey = createKey;
			this.previousRequestId = previousRequestId;
			this.now = now;
		}
	}
}
