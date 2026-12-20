package com.naisa.domain.quote.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.naisa.domain.quote.domain.QuoteOfferState;
import com.naisa.domain.quote.domain.QuoteRequest;
import com.naisa.domain.quote.domain.QuoteRequestStatus;
import com.naisa.domain.quote.service.AdminOfferSummary;
import com.naisa.domain.quote.service.AdminQuoteFilter;
import com.naisa.domain.quote.service.AdminQuoteRequestSummary;

/**
 * 관리자 견적 현황. 조회만 하며 관리자인지는 부르는 쪽이 확인한다.
 * 한 번이라도 게시된 요청만 다루고, 프로젝트가 지워진 요청도 운영 기록이라 함께 보여 준다.
 */
@Mapper
public interface AdminQuoteRepository {

	/** 기간은 게시 시각 기준이다. 업체 조건은 그 업체가 견적을 낸 요청을 찾는다. */
	String REQUESTS = """
		FROM quote_request r WHERE r.published_at IS NOT NULL
		<if test="status != null">AND r.status = #{status}</if>
		<if test="filter.period.start != null">AND r.published_at &gt;= #{filter.period.start}</if>
		<if test="filter.period.end != null">AND r.published_at &lt; #{filter.period.end}</if>
		<if test="filter.companyId != null">
		AND EXISTS (SELECT 1 FROM quote_offer o WHERE o.request_id = r.id AND o.company_id = #{filter.companyId})
		</if>
		<if test="filter.q != null">
		AND (EXISTS (SELECT 1 FROM quote_offer o JOIN moving_company c ON c.id = o.company_id
		       WHERE o.request_id = r.id AND c.name LIKE CONCAT('%', #{filter.q}, '%'))
		  <if test="filter.number != null">OR r.id = #{filter.number}</if>)
		</if>
		""";

	/** 최근 게시 순 */
	@Select("""
		<script>
		SELECT r.id, r.status, r.from_region, r.to_region, r.move_date, r.preferred_time, r.move_type,
		       (SELECT COUNT(*) FROM quote_offer o WHERE o.request_id = r.id) AS offer_count,
		       r.published_at, r.closes_at, r.cancelled_at
		""" + REQUESTS + "ORDER BY r.published_at DESC, r.id DESC LIMIT #{size} OFFSET #{offset}</script>")
	List<AdminQuoteRequestSummary> findRequests(@Param("status") QuoteRequestStatus status,
		@Param("filter") AdminQuoteFilter filter, @Param("size") int size, @Param("offset") long offset);

	@Select("<script>SELECT COUNT(*) " + REQUESTS + "</script>")
	long countRequests(@Param("status") QuoteRequestStatus status, @Param("filter") AdminQuoteFilter filter);

	@Select("SELECT * FROM quote_request WHERE id = #{id} AND published_at IS NOT NULL")
	Optional<QuoteRequest> findRequest(Long id);

	/** 조회 시각의 견적 상태. {@link com.naisa.domain.quote.domain.QuoteOffer#stateAt}과 같은 기준이다. */
	String STATE = """
		CASE WHEN o.status &lt;&gt; 'SUBMITTED' THEN o.status WHEN o.valid_until &lt; #{now} THEN 'EXPIRED' ELSE 'VALID' END
		""";

	/** {@link AdminOfferSummary}의 항목 순서와 같아야 한다. */
	String OFFER_COLUMNS = "SELECT o.id, o.request_id, o.company_id, c.name AS company_name, " + STATE + """
		AS state, o.revision, o.total_won, o.valid_until, o.submitted_at, o.updated_at, o.withdrawn_at
		""";

	/** 기간은 처음 제출한 시각 기준이다. 수정해도 바뀌지 않는다. */
	String OFFERS = """
		FROM quote_offer o JOIN moving_company c ON c.id = o.company_id
		<where>
		<if test="state != null">
		""" + STATE + """
		= #{state}</if>
		<if test="filter.period.start != null">AND o.submitted_at &gt;= #{filter.period.start}</if>
		<if test="filter.period.end != null">AND o.submitted_at &lt; #{filter.period.end}</if>
		<if test="filter.companyId != null">AND o.company_id = #{filter.companyId}</if>
		<if test="filter.q != null">
		AND (c.name LIKE CONCAT('%', #{filter.q}, '%')
		  <if test="filter.number != null">OR o.id = #{filter.number} OR o.request_id = #{filter.number}</if>)
		</if>
		</where>
		""";

	/** 최근 제출 순 */
	@Select("<script>" + OFFER_COLUMNS + OFFERS
		+ "ORDER BY o.submitted_at DESC, o.id DESC LIMIT #{size} OFFSET #{offset}</script>")
	List<AdminOfferSummary> findOffers(@Param("state") QuoteOfferState state, @Param("filter") AdminQuoteFilter filter,
		@Param("now") LocalDateTime now, @Param("size") int size, @Param("offset") long offset);

	@Select("<script>SELECT COUNT(*) " + OFFERS + "</script>")
	long countOffers(@Param("state") QuoteOfferState state, @Param("filter") AdminQuoteFilter filter,
		@Param("now") LocalDateTime now);

	/** 요청 하나가 받은 견적(먼저 낸 순) */
	@Select("<script>" + OFFER_COLUMNS
		+ "FROM quote_offer o JOIN moving_company c ON c.id = o.company_id WHERE o.request_id = #{requestId} ORDER BY o.id</script>")
	List<AdminOfferSummary> findOffersOf(@Param("requestId") Long requestId, @Param("now") LocalDateTime now);
}
