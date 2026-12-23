package com.naisa.domain.quote.repository;

import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** Retention is unchanged; this query only detects unfinished business. */
@Mapper
public interface AccountQuoteRepository {

	@Select("""
		SELECT (
		  EXISTS(SELECT 1 FROM quote_request r JOIN move_project p ON p.id = r.project_id
		    WHERE p.owner_id = #{userId} AND r.status = 'OPEN')
		  OR EXISTS(SELECT 1 FROM quote_offer o JOIN quote_request r ON r.id = o.request_id
		    JOIN move_project p ON p.id = r.project_id JOIN moving_company c ON c.id = o.company_id
		    WHERE (p.owner_id = #{userId} OR c.manager_id = #{userId})
		      AND o.status = 'SUBMITTED' AND o.valid_until > #{now} AND r.status IN ('OPEN', 'CLOSED'))
		  OR EXISTS(SELECT 1 FROM moving_match m JOIN quote_offer o ON o.id = m.offer_id
		    JOIN moving_company c ON c.id = o.company_id JOIN move_project p ON p.id = m.project_id
		    WHERE (p.owner_id = #{userId} OR c.manager_id = #{userId} OR m.selected_by = #{userId})
		      AND m.state IN ('PENDING', 'CONFIRMED', 'CANCEL_PENDING', 'IN_PROGRESS'))
		)
		""")
	boolean hasUnfinishedBusiness(@Param("userId") Long userId, @Param("now") LocalDateTime now);
}
