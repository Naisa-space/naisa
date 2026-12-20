package com.naisa.domain.quote.repository;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.naisa.domain.quote.domain.MatchState;
import com.naisa.domain.quote.domain.MovingMatch;
import com.naisa.domain.quote.service.AdminMatchBasis;
import com.naisa.domain.quote.service.AdminMatchSummary;
import com.naisa.domain.quote.service.AdminQuoteFilter;

/** 관리자 매칭 현황. 조회만 하며 관리자인지는 부르는 쪽이 확인한다. 프로젝트가 지워진 매칭도 보여 준다. */
@Mapper
public interface AdminMatchRepository {

	/** {@link AdminMatchSummary}의 항목 순서와 같아야 한다. */
	String SELECT = """
		SELECT m.id, m.request_id, m.offer_id, o.company_id, c.name AS company_name, m.state, m.offer_total_won,
		       r.from_region, r.to_region, r.move_date, r.move_type, m.selected_at, m.confirmed_at, m.started_at,
		       m.completed_at, m.closed_at, m.close_reason, m.updated_at
		""";

	String FROM = """
		FROM moving_match m
		JOIN quote_offer o ON o.id = m.offer_id
		JOIN moving_company c ON c.id = o.company_id
		JOIN quote_request r ON r.id = m.request_id
		""";

	/** 기준 시각. 취소는 상태와 종료 시각으로 찾는다. */
	String BASIS = """
		<choose>
		  <when test="basis.name() == 'CONFIRMED'">m.confirmed_at</when>
		  <when test="basis.name() == 'COMPLETED'">m.completed_at</when>
		  <when test="basis.name() == 'CANCELLED'">CASE WHEN m.state = 'CANCELLED' THEN m.closed_at END</when>
		  <otherwise>m.selected_at</otherwise>
		</choose>
		""";

	String WHERE = "WHERE " + BASIS + " IS NOT NULL "
		+ "<if test=\"filter.period.start != null\">AND " + BASIS + " &gt;= #{filter.period.start}</if> "
		+ "<if test=\"filter.period.end != null\">AND " + BASIS + " &lt; #{filter.period.end}</if> "
		+ MovingMatchRepository.STATES + """
		<if test="filter.companyId != null">AND o.company_id = #{filter.companyId}</if>
		<if test="filter.q != null">
		AND (c.name LIKE CONCAT('%', #{filter.q}, '%')
		  <if test="filter.number != null">OR m.id = #{filter.number} OR m.request_id = #{filter.number}</if>)
		</if>
		""";

	/** 최근에 상태가 바뀐 순 */
	@Select("<script>" + SELECT + FROM + WHERE + "ORDER BY m.updated_at DESC, m.id DESC LIMIT #{size} OFFSET #{offset}</script>")
	List<AdminMatchSummary> findAll(@Param("states") List<MatchState> states, @Param("basis") AdminMatchBasis basis,
		@Param("filter") AdminQuoteFilter filter, @Param("size") int size, @Param("offset") long offset);

	@Select("<script>SELECT COUNT(*) " + FROM + WHERE + "</script>")
	long count(@Param("states") List<MatchState> states, @Param("basis") AdminMatchBasis basis,
		@Param("filter") AdminQuoteFilter filter);

	@Select(SELECT + FROM + "WHERE m.id = #{id}")
	Optional<AdminMatchSummary> findSummary(Long id);

	@Select(MovingMatchRepository.SELECT + "WHERE m.id = #{id}")
	Optional<MovingMatch> find(Long id);
}
