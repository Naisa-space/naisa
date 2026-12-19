package com.naisa.domain.quote.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.naisa.domain.quote.domain.MatchSide;
import com.naisa.domain.quote.domain.MatchState;
import com.naisa.domain.quote.domain.MovingMatch;

/** 업체 매칭. 요청자는 프로젝트 ID, 업체는 업체 ID를 항상 조건에 넣어 남의 매칭에 닿지 않게 한다. */
@Mapper
public interface MovingMatchRepository {

	String SELECT = "SELECT m.*, o.company_id FROM moving_match m JOIN quote_offer o ON o.id = m.offer_id ";

	@Insert("""
		INSERT INTO moving_match (project_id, request_id, offer_id, offer_revision, offer_total_won, offer_valid_until,
			offer_content, select_key, state, selected_by, selected_at, updated_at)
		VALUES (#{row.projectId}, #{row.requestId}, #{row.offerId}, #{row.offerRevision}, #{row.offerTotalWon},
			#{row.offerValidUntil}, #{row.offerContent}, #{row.selectKey}, 'PENDING', #{row.userId}, #{row.now}, #{row.now})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "row.id", keyColumn = "id")
	int insert(@Param("row") MatchRow row);

	@Select(SELECT + "WHERE m.id = #{id} AND m.project_id = #{projectId}")
	Optional<MovingMatch> findInProject(@Param("id") Long id, @Param("projectId") Long projectId);

	@Select(SELECT + "WHERE m.id = #{id} AND o.company_id = #{companyId}")
	Optional<MovingMatch> findOfCompany(@Param("id") Long id, @Param("companyId") Long companyId);

	@Select(SELECT + "WHERE m.request_id = #{requestId} AND m.select_key = #{selectKey}")
	Optional<MovingMatch> findByKey(@Param("requestId") Long requestId, @Param("selectKey") String selectKey);

	/** 프로젝트의 매칭 자리를 차지한 매칭(진행 중이거나 완료). 많아야 하나다. */
	@Select(SELECT + """
		WHERE m.project_id = #{projectId}
		AND m.state IN ('PENDING', 'CONFIRMED', 'CANCEL_PENDING', 'IN_PROGRESS', 'COMPLETED')
		""")
	Optional<MovingMatch> findOccupying(Long projectId);

	@Insert("""
		INSERT INTO moving_match_event (match_id, type, state, actor_side, actor_id, reason, created_at)
		VALUES (#{matchId}, #{type}, #{state}, #{side}, #{actorId}, #{reason}, #{now})
		""")
	int insertEvent(@Param("matchId") Long matchId, @Param("type") String type, @Param("state") MatchState state,
		@Param("side") MatchSide side, @Param("actorId") Long actorId, @Param("reason") String reason,
		@Param("now") LocalDateTime now);

	/** 먼저 일어난 순 */
	@Select("SELECT type, state, actor_side, reason, created_at FROM moving_match_event WHERE match_id = #{matchId} ORDER BY id")
	List<EventRow> findEvents(Long matchId);

	record EventRow(String type, MatchState state, MatchSide actorSide, String reason, LocalDateTime createdAt) {
	}

	/** 새 매칭. 넣은 뒤 {@code id}가 채워진다. */
	final class MatchRow {
		public Long id;
		public Long projectId;
		public Long requestId;
		public Long offerId;
		public int offerRevision;
		public long offerTotalWon;
		public LocalDateTime offerValidUntil;
		public String offerContent;
		public String selectKey;
		public Long userId;
		public LocalDateTime now;
	}
}
