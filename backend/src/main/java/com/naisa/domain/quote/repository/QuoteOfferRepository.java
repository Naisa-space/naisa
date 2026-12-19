package com.naisa.domain.quote.repository;

import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.naisa.domain.quote.domain.QuoteOffer;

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
}
