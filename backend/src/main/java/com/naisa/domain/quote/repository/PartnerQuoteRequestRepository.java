package com.naisa.domain.quote.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.naisa.domain.partner.service.PartnerCoverage;
import com.naisa.domain.quote.domain.QuoteRequest;
import com.naisa.domain.quote.service.PartnerRequestFilter;

/**
 * 업체가 보는 견적 요청. 프로젝트 참여자가 아니므로 프로젝트 ID로 찾지 않고,
 * 게시된 요청만 다루며 삭제된 프로젝트의 요청은 뺀다. 주소·프로젝트·작성자는 응답에 담지 않는다.
 */
@Mapper
public interface PartnerQuoteRequestRepository {

	/** 모집 중이고 마감 전이며 업체의 서비스 지역·이사 유형에 들고 아직 견적을 내지 않은 요청. regions가 비면 부르지 않는다. */
	String NEW_REQUESTS = """
		FROM quote_request r
		JOIN move_project p ON p.id = r.project_id AND p.deleted_at IS NULL
		WHERE r.status = 'OPEN' AND r.closes_at &gt; #{now}
		  AND r.from_region IN
		  <foreach collection="coverage.regions" item="code" open="(" separator="," close=")">#{code}</foreach>
		  <if test="!coverage.moveTypes.isEmpty()">
		  AND r.move_type IN
		  <foreach collection="coverage.moveTypes" item="code" open="(" separator="," close=")">#{code}</foreach>
		  </if>
		  AND NOT EXISTS (SELECT 1 FROM quote_offer o WHERE o.request_id = r.id AND o.company_id = #{companyId})
		  <if test="filter.fromRegion != null">AND r.from_region = #{filter.fromRegion}</if>
		  <if test="filter.toRegion != null">AND r.to_region = #{filter.toRegion}</if>
		  <if test="filter.moveDateFrom != null">AND r.move_date &gt;= #{filter.moveDateFrom}</if>
		  <if test="filter.moveDateTo != null">AND r.move_date &lt;= #{filter.moveDateTo}</if>
		  <if test="filter.moveType != null">AND r.move_type = #{filter.moveType}</if>
		""";

	/** 최근 게시 순. 같은 시각이면 ID 큰 순 */
	@Select("""
		<script>
		SELECT r.id, r.from_region, r.to_region, r.move_date, r.preferred_time, r.move_type,
		       r.include_inventory, r.attach_layout, r.published_at, r.closes_at
		""" + NEW_REQUESTS + """
		ORDER BY r.published_at DESC, r.id DESC LIMIT #{size} OFFSET #{offset}
		</script>
		""")
	List<NewRequestRow> findNew(@Param("companyId") Long companyId, @Param("coverage") PartnerCoverage coverage, @Param("filter") PartnerRequestFilter filter,
		@Param("now") LocalDateTime now, @Param("size") int size, @Param("offset") long offset);

	@Select("<script>SELECT COUNT(*) " + NEW_REQUESTS + "</script>")
	long countNew(@Param("companyId") Long companyId, @Param("coverage") PartnerCoverage coverage, @Param("filter") PartnerRequestFilter filter,
		@Param("now") LocalDateTime now);

	/** 한 번이라도 게시된 요청. 작성 중인 요청과 게시 전에 취소한 요청은 업체에 없는 것으로 본다. */
	@Select("""
		SELECT r.* FROM quote_request r
		JOIN move_project p ON p.id = r.project_id AND p.deleted_at IS NULL
		WHERE r.id = #{id} AND r.published_at IS NOT NULL
		""")
	Optional<QuoteRequest> findPublished(Long id);

	/** 본인이 견적을 낸 요청들. 업체 확인은 견적을 찾을 때 끝났다. */
	@Select("""
		<script>
		SELECT * FROM quote_request WHERE id IN
		<foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
		</script>
		""")
	List<QuoteRequest> findByIds(@Param("ids") List<Long> ids);

	/** 제출·변경 동안 요청자의 취소와 마감 정리를 기다리게 한다. */
	@Select("SELECT * FROM quote_request WHERE id = #{id} AND published_at IS NOT NULL FOR UPDATE")
	Optional<QuoteRequest> lock(Long id);

	/** 목록 한 줄. 지역은 시·도 코드까지만 담는다. 시각은 UTC */
	record NewRequestRow(Long id, String fromRegion, String toRegion, LocalDate moveDate, String preferredTime,
		String moveType, boolean includeInventory, boolean attachLayout, LocalDateTime publishedAt,
		LocalDateTime closesAt) {
	}
}
