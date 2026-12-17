package com.naisa.domain.partner.repository;

import java.util.List;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 업체의 서비스 가능 지역과 제공 서비스. 저장은 지우고 다시 넣는 전체 교체다. */
@Mapper
public interface CompanyOfferingRepository {

	@Select("SELECT region_code FROM moving_company_region WHERE company_id = #{companyId} ORDER BY region_code")
	List<String> findRegions(Long companyId);

	@Delete("DELETE FROM moving_company_region WHERE company_id = #{companyId}")
	int deleteRegions(Long companyId);

	@Insert("""
		<script>
		INSERT INTO moving_company_region (company_id, region_code) VALUES
		<foreach collection="codes" item="code" separator=",">(#{companyId}, #{code})</foreach>
		</script>
		""")
	int insertRegions(@Param("companyId") Long companyId, @Param("codes") List<String> codes);

	@Select("SELECT service_code FROM moving_company_service WHERE company_id = #{companyId} ORDER BY service_code")
	List<String> findServices(Long companyId);

	@Delete("DELETE FROM moving_company_service WHERE company_id = #{companyId}")
	int deleteServices(Long companyId);

	@Insert("""
		<script>
		INSERT INTO moving_company_service (company_id, service_code) VALUES
		<foreach collection="codes" item="code" separator=",">(#{companyId}, #{code})</foreach>
		</script>
		""")
	int insertServices(@Param("companyId") Long companyId, @Param("codes") List<String> codes);
}
