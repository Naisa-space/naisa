package com.naisa.domain.quote.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.quote.domain.MatchCloseReason;
import com.naisa.domain.quote.domain.MatchSide;
import com.naisa.domain.quote.domain.MatchState;
import com.naisa.domain.quote.domain.MovingMatch;
import com.naisa.domain.quote.service.MatchEvent;
import com.naisa.domain.quote.service.MatchSort;
import com.naisa.domain.quote.service.MatchSummary;
import com.naisa.domain.quote.service.RequesterMatchSummary;

/** 업체 매칭. 요청자는 프로젝트 ID, 업체는 업체 ID를 항상 조건에 넣어 남의 매칭에 닿지 않게 한다. */
@Mapper
public interface MovingMatchRepository {

	String SELECT = "SELECT m.*, o.company_id FROM moving_match m JOIN quote_offer o ON o.id = m.offer_id ";

	@Insert("""
		INSERT INTO moving_match (project_id, request_id, offer_id, offer_revision, offer_total_won, offer_valid_until,
			offer_content, select_key, state, selected_by, selected_at, contact_name,
			contact_phone, updated_at)
		VALUES (#{row.projectId}, #{row.requestId}, #{row.offerId}, #{row.offerRevision}, #{row.offerTotalWon},
			#{row.offerValidUntil}, #{row.offerContent}, #{row.selectKey}, 'PENDING', #{row.userId}, #{row.now},
			#{row.contactName}, #{row.contactPhone}, #{row.now})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "row.id", keyColumn = "id")
	int insert(@Param("row") MatchRow row);

	@Select(SELECT + "WHERE m.id = #{id} AND m.project_id = #{projectId}")
	Optional<MovingMatch> findInProject(@Param("id") Long id, @Param("projectId") Long projectId);

	@Select(SELECT + "WHERE m.id = #{id} AND o.company_id = #{companyId}")
	Optional<MovingMatch> findOfCompany(@Param("id") Long id, @Param("companyId") Long companyId);

	@Select(SELECT + "WHERE m.request_id = #{requestId} AND m.select_key = #{selectKey}")
	Optional<MovingMatch> findByKey(@Param("requestId") Long requestId, @Param("selectKey") String selectKey);

	/** 프로젝트의 매칭 자리를 차지한 매칭(진행 중이거나 완료). DB가 하나로 막는다. */
	@Select(SELECT + "WHERE m.occupied_project_id = #{projectId}")
	Optional<MovingMatch> findOccupying(Long projectId);

	/** {@link MatchSummary}와 {@link RequesterMatchSummary}의 공통 항목 순서와 같아야 한다. */
	String SUMMARY = """
		m.request_id, m.state, c.name AS company_name, m.offer_total_won, r.from_region, r.to_region, r.move_date,
		       r.preferred_time, r.move_type, m.offer_valid_until, m.selected_at, m.confirmed_at, m.updated_at, m.close_reason
		FROM moving_match m
		JOIN quote_offer o ON o.id = m.offer_id
		JOIN moving_company c ON c.id = o.company_id
		JOIN quote_request r ON r.id = m.request_id
		""";

	String STATES = """
		<if test="states != null and !states.isEmpty()">
		AND m.state IN <foreach collection="states" item="state" open="(" separator="," close=")">#{state}</foreach>
		</if>
		""";

	String PAGE = """
		<choose>
		  <when test="sort.name() == 'MOVE_DATE'">ORDER BY r.move_date, m.id</when>
		  <otherwise>ORDER BY m.updated_at DESC, m.id DESC</otherwise>
		</choose>
		LIMIT #{size} OFFSET #{offset}
		""";

	/** 업체가 받은 매칭. states가 비면 전체 */
	@Select("<script>SELECT m.id, " + SUMMARY + "WHERE o.company_id = #{companyId} " + STATES + PAGE + "</script>")
	List<MatchSummary> findAllOfCompany(@Param("companyId") Long companyId, @Param("states") List<MatchState> states,
		@Param("sort") MatchSort sort, @Param("size") int size, @Param("offset") long offset);

	@Select("<script>SELECT COUNT(*) FROM moving_match m JOIN quote_offer o ON o.id = m.offer_id "
		+ "WHERE o.company_id = #{companyId} " + STATES + "</script>")
	long countOfCompany(@Param("companyId") Long companyId, @Param("states") List<MatchState> states);

	String OF_PROJECTS = """
		JOIN move_project p ON p.id = m.project_id AND p.deleted_at IS NULL
		WHERE <choose><when test="projectId != null">m.project_id = #{projectId}</when><otherwise>p.owner_id = #{ownerId}</otherwise></choose>
		""";

	/** projectId를 주면 그 프로젝트의 매칭, 비우면 ownerId가 소유한 모든 프로젝트의 매칭 */
	@Select("<script>SELECT m.id, m.project_id, p.name AS project_name, " + SUMMARY + OF_PROJECTS + STATES + PAGE + "</script>")
	List<RequesterMatchSummary> findAllOfRequester(@Param("projectId") Long projectId, @Param("ownerId") Long ownerId,
		@Param("states") List<MatchState> states, @Param("sort") MatchSort sort, @Param("size") int size,
		@Param("offset") long offset);

	@Select("<script>SELECT COUNT(*) FROM moving_match m " + OF_PROJECTS + STATES + "</script>")
	long countOfRequester(@Param("projectId") Long projectId, @Param("ownerId") Long ownerId,
		@Param("states") List<MatchState> states);

	/* 상태 변경은 모두 지금 상태를 조건으로 건다. 먼저 바뀐 매칭이면 0행이다. */

	/** 선택 당시 유효기간이 남아 있을 때만 확정한다. */
	@Update("UPDATE moving_match SET state = 'CONFIRMED', confirmed_at = #{now}, updated_at = #{now} "
		+ "WHERE id = #{id} AND state = 'PENDING' AND offer_valid_until >= #{now}")
	int confirm(@Param("id") Long id, @Param("now") LocalDateTime now);

	/** 답을 받지 못한 채 유효기간이 지난 매칭 */
	@Select(SELECT + "WHERE m.state = 'PENDING' AND m.offer_valid_until < #{now} ORDER BY m.id")
	List<MovingMatch> findOverdue(LocalDateTime now);

	/** 그날로 예정된 확정 매칭. 알리기 직전에 다시 확인해야 한다. */
	@Select(SELECT + "JOIN quote_request r ON r.id = m.request_id "
		+ "WHERE m.state = 'CONFIRMED' AND r.move_date = #{moveDate} ORDER BY m.id")
	List<MovingMatch> findConfirmedOn(LocalDate moveDate);

	@Select(SELECT + "WHERE m.request_id = #{requestId} AND m.state = 'PENDING'")
	Optional<MovingMatch> findPending(Long requestId);

	/** 취소를 요청한다. 이전에 거절된 요청이 있으면 새 요청으로 덮고, 지난 기록은 이력에 남는다. */
	@Update("""
		UPDATE moving_match SET state = 'CANCEL_PENDING', cancel_requested_side = #{side}, cancel_requested_by = #{userId},
		    cancel_requested_at = #{now}, cancel_reason = #{reason}, cancel_rejected_at = NULL, updated_at = #{now}
		WHERE id = #{id} AND state = 'CONFIRMED'
		""")
	int requestCancel(@Param("id") Long id, @Param("side") MatchSide side, @Param("userId") Long userId,
		@Param("reason") String reason, @Param("now") LocalDateTime now);

	/** 상대가 취소를 받아들였다. */
	@Update("""
		UPDATE moving_match SET state = 'CANCELLED', close_reason = 'CANCEL_AGREED', cancel_approved_by = #{userId},
		    contact_name = NULL, contact_phone = NULL, closed_at = #{now}, updated_at = #{now}
		WHERE id = #{id} AND state = 'CANCEL_PENDING'
		""")
	int approveCancel(@Param("id") Long id, @Param("userId") Long userId, @Param("now") LocalDateTime now);

	/** 상대가 취소를 거절해 확정 상태로 돌아간다. */
	@Update("UPDATE moving_match SET state = 'CONFIRMED', cancel_rejected_at = #{now}, updated_at = #{now} "
		+ "WHERE id = #{id} AND state = 'CANCEL_PENDING'")
	int rejectCancel(@Param("id") Long id, @Param("now") LocalDateTime now);

	@Update("UPDATE moving_match SET state = 'IN_PROGRESS', started_at = #{now}, updated_at = #{now} "
		+ "WHERE id = #{id} AND state = 'CONFIRMED'")
	int start(@Param("id") Long id, @Param("now") LocalDateTime now);

	@Update("UPDATE moving_match SET state = 'COMPLETED', completed_at = #{now}, updated_at = #{now} "
		+ "WHERE id = #{id} AND state = 'IN_PROGRESS'")
	int complete(@Param("id") Long id, @Param("now") LocalDateTime now);

	@Update("""
		UPDATE moving_match SET state = #{to}, close_reason = #{closeReason}, reject_reason = #{rejectReason},
		    contact_name = NULL, contact_phone = NULL, closed_at = #{now}, updated_at = #{now}
		WHERE id = #{id} AND state = 'PENDING'
		""")
	int closePending(@Param("id") Long id, @Param("to") MatchState to, @Param("closeReason") MatchCloseReason closeReason,
		@Param("rejectReason") String rejectReason, @Param("now") LocalDateTime now);

	/** 업체가 거절한 적 있는 견적인지 */
	@Select("SELECT COUNT(*) > 0 FROM moving_match WHERE offer_id = #{offerId} AND state = 'REJECTED'")
	boolean existsRejected(Long offerId);

	@Insert("""
		INSERT INTO moving_match_event (match_id, type, state, actor_side, actor_id, reason, created_at)
		VALUES (#{row.matchId}, #{row.type}, #{row.state}, #{row.side}, #{row.actorId}, #{row.reason}, #{row.now})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "row.id", keyColumn = "id")
	int insertEvent(@Param("row") EventRow row);

	/** 먼저 일어난 순 */
	@Select("SELECT type, state, actor_side, reason, created_at FROM moving_match_event WHERE match_id = #{matchId} ORDER BY id")
	List<MatchEvent> findEvents(Long matchId);

	/** 새 이력. 넣은 뒤 {@code id}가 채워진다. */
	final class EventRow {
		public Long id;
		public final Long matchId;
		public final String type;
		public final MatchState state;
		public final MatchSide side;
		public final Long actorId;
		public final String reason;
		public final LocalDateTime now;

		public EventRow(Long matchId, String type, MatchState state, MatchSide side, Long actorId, String reason,
			LocalDateTime now) {
			this.matchId = matchId;
			this.type = type;
			this.state = state;
			this.side = side;
			this.actorId = actorId;
			this.reason = reason;
			this.now = now;
		}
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
		public String contactName;
		public String contactPhone;
		public Long userId;
		public LocalDateTime now;
	}
}
