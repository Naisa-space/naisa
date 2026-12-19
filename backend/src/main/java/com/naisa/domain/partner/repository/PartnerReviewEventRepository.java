package com.naisa.domain.partner.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.naisa.domain.partner.domain.PartnerReviewEvent;

/** 업체 가입 검토 이력. 추가만 하고 고치거나 지우지 않는다. */
@Mapper
public interface PartnerReviewEventRepository {

	@Insert("""
		INSERT INTO partner_review_event (company_id, event_type, actor_id, reason, created_at)
		VALUES (#{companyId}, #{type}, #{actorId}, #{reason}, #{now})
		""")
	int insert(@Param("companyId") Long companyId, @Param("type") PartnerReviewEvent.Type type,
		@Param("actorId") Long actorId, @Param("reason") String reason, @Param("now") LocalDateTime now);

	@Select("""
		SELECT id, company_id, event_type, actor_id, reason, created_at
		FROM partner_review_event WHERE company_id = #{companyId} ORDER BY id
		""")
	List<PartnerReviewEvent> findByCompany(Long companyId);
}
