package com.naisa.domain.partner.repository;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 견적 대상 업체 찾기. 지역 코드·서비스 코드만 쓰고 주소 등 개인 정보는 보지 않는다. */
@Mapper
public interface PartnerDirectoryRepository {

	/**
	 * 승인·이용 중·영업 중이고 그 지역을 서비스하는 업체. 이사 유형을 하나라도 설정한 업체는
	 * 요청한 유형을 제공해야 하고, 아직 유형을 설정하지 않은 업체는 지역만 본다.
	 */
	@Select("""
		<script>
		SELECT c.id, c.name FROM moving_company c
		JOIN moving_company_region r ON r.company_id = c.id AND r.region_code = #{regionCode}
		WHERE c.approval_status = 'APPROVED' AND c.service_status = 'ACTIVE' AND c.business_status = 'OPEN'
		<if test="moveType != null">
		  AND (NOT EXISTS (SELECT 1 FROM moving_company_service s WHERE s.company_id = c.id
		         AND s.service_code IN <foreach collection="moveTypes" item="code" open="(" separator="," close=")">#{code}</foreach>)
		       OR EXISTS (SELECT 1 FROM moving_company_service s WHERE s.company_id = c.id AND s.service_code = #{moveType}))
		</if>
		ORDER BY c.id
		</script>
		""")
	List<EligiblePartner> findEligible(@Param("regionCode") String regionCode, @Param("moveType") String moveType,
		@Param("moveTypes") List<String> moveTypes);

	/** 승인·이용 상태와 관계없이 이름만 찾는다. 이미 받은 견적을 보여 줄 때 쓴다. */
	@Select("""
		<script>
		SELECT id, name FROM moving_company WHERE id IN
		<foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
		</script>
		""")
	List<EligiblePartner> findNames(@Param("ids") List<Long> ids);

	/** 업체마다 관리 회원. 승인·이용 상태는 보지 않는다. */
	@Select("""
		<script>
		SELECT id, manager_id FROM moving_company WHERE id IN
		<foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
		ORDER BY manager_id
		</script>
		""")
	List<PartnerManager> findManagers(@Param("ids") List<Long> ids);

	record EligiblePartner(Long id, String name) {
	}

	record PartnerManager(Long companyId, Long managerId) {
	}
}
