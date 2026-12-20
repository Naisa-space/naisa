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

import com.naisa.domain.quote.domain.OfferChangeType;
import com.naisa.domain.quote.domain.OfferCost;
import com.naisa.domain.quote.domain.OfferCostKind;
import com.naisa.domain.quote.domain.OfferExpired;
import com.naisa.domain.quote.domain.QuoteOffer;
import com.naisa.domain.quote.domain.QuoteOfferState;

/** 업체 견적. 업체 쪽 조회는 항상 업체 ID를 조건에 넣어 다른 업체 견적에 닿지 않게 한다. */
@Mapper
public interface QuoteOfferRepository {

	/** {@link QuoteOffer}의 항목 순서와 같아야 한다. */
	String COLUMNS = """
		o.id, o.request_id, o.company_id, o.submit_key, o.status, o.revision, o.base_won, o.total_won,
		o.vehicle_size, o.vehicle_count, o.crew_count, o.valid_until, o.submitted_by, o.submitted_at, o.updated_at,
		o.withdrawn_at, o.withdraw_reason
		""";

	@Select("SELECT " + COLUMNS + " FROM quote_offer o WHERE o.request_id = #{requestId} AND o.company_id = #{companyId}")
	Optional<QuoteOffer> findByRequest(@Param("requestId") Long requestId, @Param("companyId") Long companyId);

	@Insert("""
		INSERT INTO quote_offer (request_id, company_id, submit_key, status, revision, base_won, total_won, vehicle_size,
			vehicle_count, crew_count, valid_until, submitted_by, submitted_at, updated_at)
		VALUES (#{row.requestId}, #{row.companyId}, #{row.submitKey}, 'SUBMITTED', 1, #{row.baseWon}, #{row.totalWon},
			#{row.vehicleSize}, #{row.vehicleCount}, #{row.crewCount}, #{row.validUntil}, #{row.userId}, #{row.now},
			#{row.now})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "row.id", keyColumn = "id")
	int insert(@Param("row") OfferRow row);

	@Select("SELECT " + COLUMNS + " FROM quote_offer o WHERE o.id = #{id} AND o.company_id = #{companyId}")
	Optional<QuoteOffer> findOwned(@Param("id") Long id, @Param("companyId") Long companyId);

	/** 요청을 잠근 뒤 지금 저장된 견적을 다시 읽는다. 잠금을 기다리는 동안 매칭이 확정됐을 수 있다. */
	@Select("SELECT " + COLUMNS + " FROM quote_offer o WHERE o.id = #{id} AND o.company_id = #{companyId} FOR UPDATE")
	Optional<QuoteOffer> lockOwned(@Param("id") Long id, @Param("companyId") Long companyId);

	/** 본인 업체 견적. 상태는 저장값이 아니라 지금 시각으로 거른다. */
	String OWNED_WHERE = """
		FROM quote_offer o JOIN quote_request r ON r.id = o.request_id
		WHERE o.company_id = #{companyId}
		<choose>
		  <when test="state != null and state.name() == 'WITHDRAWN'">AND o.status = 'WITHDRAWN'</when>
		  <when test="state != null and state.name() == 'EXPIRED'">AND o.status = 'SUBMITTED' AND o.valid_until &lt; #{now}</when>
		  <when test="state != null and (state.name() == 'MATCHED' or state.name() == 'CLOSED')">AND o.status = #{state}</when>
		  <when test="state != null">AND o.status = 'SUBMITTED' AND o.valid_until &gt;= #{now}</when>
		</choose>
		""";

	/** 최근에 바꾼 견적부터 */
	@Select("<script>SELECT " + COLUMNS + OWNED_WHERE
		+ " ORDER BY o.updated_at DESC, o.id DESC LIMIT #{size} OFFSET #{offset}</script>")
	List<QuoteOffer> findAllOwned(@Param("companyId") Long companyId, @Param("state") QuoteOfferState state,
		@Param("now") LocalDateTime now, @Param("size") int size, @Param("offset") long offset);

	@Select("<script>SELECT COUNT(*) " + OWNED_WHERE + "</script>")
	long countOwned(@Param("companyId") Long companyId, @Param("state") QuoteOfferState state,
		@Param("now") LocalDateTime now);

	/** 내용을 바꾸고 revision을 올린다. 화면이 본 revision과 다르거나 철회됐으면 0행이다. */
	@Update("""
		UPDATE quote_offer
		SET base_won = #{row.baseWon}, total_won = #{row.totalWon}, vehicle_size = #{row.vehicleSize},
		    vehicle_count = #{row.vehicleCount}, crew_count = #{row.crewCount}, valid_until = #{row.validUntil},
		    revision = revision + 1, updated_at = #{row.now}
		WHERE id = #{row.id} AND status = 'SUBMITTED' AND revision = #{revision}
		""")
	int update(@Param("row") OfferRow row, @Param("revision") int revision);

	@Update("""
		UPDATE quote_offer SET status = 'WITHDRAWN', withdrawn_at = #{now}, withdraw_reason = #{reason},
		    revision = revision + 1, updated_at = #{now}
		WHERE id = #{id} AND status = 'SUBMITTED'
		""")
	int withdraw(@Param("id") Long id, @Param("reason") String reason, @Param("now") LocalDateTime now);

	/** 매칭을 확정한 견적 */
	@Update("UPDATE quote_offer SET status = 'MATCHED', updated_at = #{now} WHERE id = #{id} AND status = 'SUBMITTED'")
	int match(@Param("id") Long id, @Param("now") LocalDateTime now);

	/** 확정한 매칭이 취소된 견적 */
	@Update("UPDATE quote_offer SET status = 'CLOSED', updated_at = #{now} WHERE id = #{id} AND status = 'MATCHED'")
	int closeMatched(@Param("id") Long id, @Param("now") LocalDateTime now);

	/** 확정하지 않은 나머지 견적을 마감한다. 철회한 견적과 내용·변경 이력은 그대로 둔다. */
	@Update("UPDATE quote_offer SET status = 'CLOSED', updated_at = #{now} "
		+ "WHERE request_id = #{requestId} AND status = 'SUBMITTED'")
	int closeRemaining(@Param("requestId") Long requestId, @Param("now") LocalDateTime now);

	/**
	 * since 이후 유효기간이 지난 견적. 요청이 취소·확정됐거나 프로젝트가 지워졌으면 뺀다.
	 * 업체의 답을 기다리던 견적은 매칭 만료로 따로 알리므로 뺀다.
	 */
	@Select("""
		SELECT o.id, o.request_id, r.project_id, o.company_id, o.valid_until, r.from_region, r.to_region, r.move_date
		FROM quote_offer o
		JOIN quote_request r ON r.id = o.request_id AND r.status IN ('OPEN', 'CLOSED')
		JOIN move_project p ON p.id = r.project_id AND p.deleted_at IS NULL
		WHERE o.status = 'SUBMITTED' AND o.valid_until < #{now} AND o.valid_until >= #{since}
		  AND NOT EXISTS (SELECT 1 FROM moving_match m WHERE m.offer_id = o.id AND m.offer_valid_until = o.valid_until
		        AND (m.state = 'PENDING' OR m.close_reason = 'OFFER_EXPIRED'))
		ORDER BY o.id
		""")
	List<OfferExpired> findExpired(@Param("since") LocalDateTime since, @Param("now") LocalDateTime now);

	@Insert("""
		INSERT INTO quote_offer_revision (offer_id, revision, change_type, total_won, content, changed_by, created_at)
		SELECT id, revision, #{type}, total_won, #{content}, #{userId}, #{now} FROM quote_offer WHERE id = #{offerId}
		""")
	int insertRevision(@Param("offerId") Long offerId, @Param("type") OfferChangeType type,
		@Param("content") String content, @Param("userId") Long userId, @Param("now") LocalDateTime now);

	/** 최근 변경부터 */
	@Select("""
		SELECT revision, change_type, total_won, content, created_at FROM quote_offer_revision
		WHERE offer_id = #{offerId} ORDER BY revision DESC
		""")
	List<RevisionRow> findRevisions(Long offerId);

	record RevisionRow(int revision, OfferChangeType changeType, long totalWon, String content, LocalDateTime createdAt) {
	}

	/** 입력한 순서대로. 종류마다 순번이 따로다. */
	@Select("""
		SELECT kind, name, amount_won, condition_text FROM quote_offer_cost
		WHERE offer_id = #{offerId} ORDER BY kind, sort_order
		""")
	List<OfferCost> findCosts(Long offerId);

	@Delete("DELETE FROM quote_offer_cost WHERE offer_id = #{offerId}")
	int deleteCosts(Long offerId);

	@Insert("""
		<script>
		INSERT INTO quote_offer_cost (offer_id, kind, sort_order, name, amount_won, condition_text) VALUES
		<foreach collection="costs" item="cost" index="i" separator=",">
		(#{offerId}, #{cost.kind}, #{i}, #{cost.name}, #{cost.amountWon}, #{cost.conditionText})
		</foreach>
		</script>
		""")
	int insertCosts(@Param("offerId") Long offerId, @Param("costs") List<OfferCost> costs);

	@Select("SELECT service_code FROM quote_offer_service WHERE offer_id = #{offerId} ORDER BY service_code")
	List<String> findServices(Long offerId);

	@Delete("DELETE FROM quote_offer_service WHERE offer_id = #{offerId}")
	int deleteServices(Long offerId);

	@Insert("""
		<script>
		INSERT INTO quote_offer_service (offer_id, service_code) VALUES
		<foreach collection="codes" item="code" separator=",">(#{offerId}, #{code})</foreach>
		</script>
		""")
	int insertServices(@Param("offerId") Long offerId, @Param("codes") List<String> codes);

	/** 요청이 받은 견적 전체(철회 포함). 요청자가 그 요청을 볼 수 있는지 확인한 뒤에만 부른다. */
	@Select("SELECT " + COLUMNS + " FROM quote_offer o WHERE o.request_id = #{requestId}")
	List<QuoteOffer> findAllReceived(Long requestId);

	/** 요청이 받은 모든 견적의 비용 항목. 견적마다 따로 읽지 않는다. */
	@Select("""
		SELECT c.offer_id, c.kind, c.name, c.amount_won, c.condition_text
		FROM quote_offer_cost c JOIN quote_offer o ON o.id = c.offer_id
		WHERE o.request_id = #{requestId} ORDER BY c.offer_id, c.kind, c.sort_order
		""")
	List<ReceivedCost> findReceivedCosts(Long requestId);

	@Select("""
		SELECT s.offer_id, s.service_code FROM quote_offer_service s JOIN quote_offer o ON o.id = s.offer_id
		WHERE o.request_id = #{requestId} ORDER BY s.offer_id, s.service_code
		""")
	List<ReceivedServiceCode> findReceivedServices(Long requestId);

	/** 이 회원이 관심 표시한 그 요청의 견적 */
	@Select("""
		SELECT f.offer_id FROM quote_offer_favorite f JOIN quote_offer o ON o.id = f.offer_id
		WHERE o.request_id = #{requestId} AND f.user_id = #{userId}
		""")
	List<Long> findFavorites(@Param("requestId") Long requestId, @Param("userId") Long userId);

	@Insert("INSERT INTO quote_offer_favorite (offer_id, user_id, created_at) VALUES (#{offerId}, #{userId}, #{now})")
	int insertFavorite(@Param("offerId") Long offerId, @Param("userId") Long userId, @Param("now") LocalDateTime now);

	@Delete("DELETE FROM quote_offer_favorite WHERE offer_id = #{offerId} AND user_id = #{userId}")
	int deleteFavorite(@Param("offerId") Long offerId, @Param("userId") Long userId);

	record ReceivedCost(Long offerId, OfferCostKind kind, String name, long amountWon, String conditionText) {
	}

	record ReceivedServiceCode(Long offerId, String serviceCode) {
	}

	/** 저장할 견적 값. 넣은 뒤 {@code id}가 채워진다. */
	final class OfferRow {
		public Long id;
		public Long requestId;
		public Long companyId;
		public String submitKey;
		public long baseWon;
		public long totalWon;
		public String vehicleSize;
		public int vehicleCount;
		public int crewCount;
		public LocalDateTime validUntil;
		public Long userId;
		public LocalDateTime now;
	}
}
