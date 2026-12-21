package com.naisa.domain.partner.repository;

import org.apache.ibatis.annotations.*;

@Mapper
public interface DemoPartnerRepository {
	@Select("SELECT id FROM moving_company WHERE manager_id = #{managerId}")
	Long findCompany(Long managerId);

	@Insert("""
		INSERT INTO moving_company (manager_id, name, phone, approval_status, created_at, updated_at)
		VALUES (#{managerId}, #{name}, '010-0000-0000', 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
		""")
	void insert(Long managerId, String name);

	@Insert("INSERT INTO moving_company_region (company_id, region_code) VALUES (#{id}, #{code})")
	void region(Long id, String code);

	@Insert("INSERT INTO moving_company_service (company_id, service_code) VALUES (#{id}, 'HOME')")
	void service(Long id);
}
