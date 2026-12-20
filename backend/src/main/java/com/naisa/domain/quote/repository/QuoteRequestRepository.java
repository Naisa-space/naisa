package com.naisa.domain.quote.repository;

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

import com.naisa.domain.quote.domain.QuoteRequest;
import com.naisa.domain.quote.service.QuoteLocation;
import com.naisa.domain.quote.service.QuoteSchedule;
import com.naisa.domain.quote.service.QuoteSiteCondition;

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

	/** 프로젝트의 모든 요청(최근 순) */
	@Select(SELECT + "WHERE project_id = #{projectId} ORDER BY id DESC")
	List<QuoteRequest> findAll(Long projectId);

	/** 진행 중(DRAFT·OPEN) 요청. 프로젝트마다 하나만 둔다. */
	@Select(SELECT + "WHERE project_id = #{projectId} AND status IN ('DRAFT', 'OPEN') ORDER BY id DESC")
	List<QuoteRequest> findActive(Long projectId);

	/** 작성 중(DRAFT)인 요청만 고친다. 게시 뒤에는 0행이다. */
	@Update("""
		UPDATE quote_request
		SET from_postal_code = #{from.postalCode}, from_address = #{from.address},
		    from_address_detail = #{from.addressDetail}, from_region = #{from.regionCode}, updated_at = #{now}
		WHERE id = #{id} AND status = 'DRAFT'
		""")
	int updateOrigin(@Param("id") Long id, @Param("from") QuoteLocation from, @Param("now") LocalDateTime now);

	@Update("""
		UPDATE quote_request
		SET to_postal_code = #{to.postalCode}, to_address = #{to.address},
		    to_address_detail = #{to.addressDetail}, to_region = #{to.regionCode}, updated_at = #{now}
		WHERE id = #{id} AND status = 'DRAFT'
		""")
	int updateDestination(@Param("id") Long id, @Param("to") QuoteLocation to, @Param("now") LocalDateTime now);

	@Update("""
		UPDATE quote_request SET move_date = #{s.moveDate}, preferred_time = #{s.preferredTime}, updated_at = #{now}
		WHERE id = #{id} AND status = 'DRAFT'
		""")
	int updateSchedule(@Param("id") Long id, @Param("s") QuoteSchedule schedule, @Param("now") LocalDateTime now);

	@Update("""
		UPDATE quote_request SET from_floor = #{c.floor}, from_elevator = #{c.elevator}, from_parking = #{c.parking},
		    updated_at = #{now}
		WHERE id = #{id} AND status = 'DRAFT'
		""")
	int updateOriginCondition(@Param("id") Long id, @Param("c") QuoteSiteCondition condition,
		@Param("now") LocalDateTime now);

	@Update("""
		UPDATE quote_request SET to_floor = #{c.floor}, to_elevator = #{c.elevator}, to_parking = #{c.parking},
		    updated_at = #{now}
		WHERE id = #{id} AND status = 'DRAFT'
		""")
	int updateDestinationCondition(@Param("id") Long id, @Param("c") QuoteSiteCondition condition,
		@Param("now") LocalDateTime now);

	@Update("UPDATE quote_request SET move_type = #{moveType}, updated_at = #{now} WHERE id = #{id} AND status = 'DRAFT'")
	int updateMoveType(@Param("id") Long id, @Param("moveType") String moveType, @Param("now") LocalDateTime now);

	@Update("UPDATE quote_request SET memo = #{memo}, updated_at = #{now} WHERE id = #{id} AND status = 'DRAFT'")
	int updateMemo(@Param("id") Long id, @Param("memo") String memo, @Param("now") LocalDateTime now);

	@Select("SELECT service_code FROM quote_request_service WHERE request_id = #{id} ORDER BY service_code")
	List<String> findServices(Long id);

	@Delete("DELETE FROM quote_request_service WHERE request_id = #{id}")
	int deleteServices(Long id);

	@Insert("""
		<script>
		INSERT INTO quote_request_service (request_id, service_code) VALUES
		<foreach collection="codes" item="code" separator=",">(#{id}, #{code})</foreach>
		</script>
		""")
	int insertServices(@Param("id") Long id, @Param("codes") List<String> codes);

	@Update("""
		UPDATE quote_request SET include_inventory = #{includeInventory}, attach_layout = #{attachLayout}, updated_at = #{now}
		WHERE id = #{id} AND status = 'DRAFT'
		""")
	int updateAttachments(@Param("id") Long id, @Param("includeInventory") boolean includeInventory,
		@Param("attachLayout") boolean attachLayout, @Param("now") LocalDateTime now);

	/** 게시: 고정본·배치 버전·마감과 상태를 한 번에 바꾼다. 작성 중일 때만 1행이다. */
	@Update("""
		UPDATE quote_request
		SET status = 'OPEN', inventory_snapshot = #{snapshot}, layout_version_id = #{layoutVersionId},
		    published_at = #{now}, closes_at = #{closesAt}, updated_at = #{now}
		WHERE id = #{id} AND status = 'DRAFT'
		""")
	int publish(@Param("id") Long id, @Param("snapshot") String snapshot, @Param("layoutVersionId") Long layoutVersionId,
		@Param("closesAt") LocalDateTime closesAt, @Param("now") LocalDateTime now);

	/** 마감 시각이 지났는데 아직 모집 중인 요청. projectId가 null이면 전체 */
	@Select("""
		<script>
		SELECT id, project_id, from_region, to_region, move_date FROM quote_request
		WHERE status = 'OPEN' AND closes_at &lt;= #{now}
		<if test="projectId != null">AND project_id = #{projectId}</if>
		ORDER BY id
		</script>
		""")
	List<QuoteRequest> findOverdue(@Param("projectId") Long projectId, @Param("now") LocalDateTime now);

	/** 마감한다. 겹쳐 실행해도 먼저 닫은 쪽만 1행이다. */
	@Update("UPDATE quote_request SET status = 'CLOSED', updated_at = #{now} "
		+ "WHERE id = #{id} AND status = 'OPEN' AND closes_at <= #{now}")
	int close(@Param("id") Long id, @Param("now") LocalDateTime now);

	/** 매칭 확정. 모집 중이거나 마감된 요청만 바꾼다. */
	@Update("UPDATE quote_request SET status = 'MATCHED', updated_at = #{now} "
		+ "WHERE id = #{id} AND status IN ('OPEN', 'CLOSED')")
	int match(@Param("id") Long id, @Param("now") LocalDateTime now);

	/** 확정한 매칭이 양측 동의로 취소되면 요청도 끝난다. 이사 조건과 고정본은 남는다. */
	@Update("""
		UPDATE quote_request SET status = 'CANCELLED', cancelled_at = #{now}, cancel_reason = #{reason}, updated_at = #{now}
		WHERE id = #{id} AND status = 'MATCHED'
		""")
	int cancelMatched(@Param("id") Long id, @Param("reason") String reason, @Param("now") LocalDateTime now);

	/** 취소. 작성 중·모집 중·마감 요청만 바꾼다. 고정본은 그대로 둔다. */
	@Update("""
		UPDATE quote_request SET status = 'CANCELLED', cancelled_at = #{now}, cancel_reason = #{reason}, updated_at = #{now}
		WHERE id = #{id} AND status IN ('DRAFT', 'OPEN', 'CLOSED')
		""")
	int cancel(@Param("id") Long id, @Param("reason") String reason, @Param("now") LocalDateTime now);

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
