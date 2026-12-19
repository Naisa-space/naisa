package com.naisa.domain.partner.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.partner.domain.MovingCompany;
import com.naisa.domain.partner.domain.PartnerApprovalStatus;
import com.naisa.domain.partner.domain.PartnerBusinessStatus;
import com.naisa.domain.partner.domain.PartnerServiceStatus;

/** 이사업체와 가입 신청. 상태 전이는 현재 상태를 조건으로 건 UPDATE로 해 겹친 요청이 서로 덮지 못하게 한다. */
@Mapper
public interface MovingCompanyRepository {

	String COLUMNS = """
		id, manager_id, name, business_number, representative_name, phone, business_address, introduction,
		approval_status, business_status, service_status, rejection_reason, service_status_reason,
		submitted_at, reviewed_at, reviewed_by, created_at, updated_at
		""";

	@Insert("""
		INSERT INTO moving_company (manager_id, name, created_at, updated_at)
		VALUES (#{managerId}, #{name}, #{now}, #{now})
		""")
	int insertDraft(@Param("managerId") Long managerId, @Param("name") String name, @Param("now") LocalDateTime now);

	@Select("SELECT " + COLUMNS + " FROM moving_company WHERE id = #{id}")
	Optional<MovingCompany> findById(Long id);

	@Select("SELECT " + COLUMNS + " FROM moving_company WHERE manager_id = #{managerId}")
	Optional<MovingCompany> findByManager(Long managerId);

	@Select("SELECT " + COLUMNS + " FROM moving_company WHERE id = #{id} FOR UPDATE")
	Optional<MovingCompany> lockById(Long id);

	@Select("SELECT " + COLUMNS + " FROM moving_company WHERE manager_id = #{managerId} FOR UPDATE")
	Optional<MovingCompany> lockByManager(Long managerId);

	@Update("""
		UPDATE moving_company
		SET name = #{name}, business_number = #{businessNumber}, representative_name = #{representativeName},
		    phone = #{phone}, business_address = #{businessAddress}, introduction = #{introduction},
		    updated_at = #{now}
		WHERE id = #{id} AND approval_status IN ('DRAFT', 'REJECTED')
		""")
	int updateApplication(@Param("id") Long id, @Param("name") String name,
		@Param("businessNumber") String businessNumber, @Param("representativeName") String representativeName,
		@Param("phone") String phone, @Param("businessAddress") String businessAddress,
		@Param("introduction") String introduction, @Param("now") LocalDateTime now);

	@Update("""
		UPDATE moving_company
		SET approval_status = 'PENDING', submitted_at = #{now}, updated_at = #{now}
		WHERE id = #{id} AND approval_status IN ('DRAFT', 'REJECTED')
		""")
	int submit(@Param("id") Long id, @Param("now") LocalDateTime now);

	/** 관리자 심사. 대기 중인 신청만 바꾼다. 반려 사유는 승인하면 비운다. */
	@Update("""
		UPDATE moving_company
		SET approval_status = #{decision}, rejection_reason = #{reason}, reviewed_by = #{adminId},
		    reviewed_at = #{now}, updated_at = #{now}
		WHERE id = #{id} AND approval_status = 'PENDING'
		""")
	int review(@Param("id") Long id, @Param("decision") PartnerApprovalStatus decision,
		@Param("reason") String reason, @Param("adminId") Long adminId, @Param("now") LocalDateTime now);

	@Update("""
		UPDATE moving_company
		SET name = #{name}, representative_name = #{representativeName}, phone = #{phone},
		    business_address = #{businessAddress}, introduction = #{introduction}, updated_at = #{now}
		WHERE id = #{id} AND approval_status = 'APPROVED'
		""")
	int updateProfile(@Param("id") Long id, @Param("name") String name,
		@Param("representativeName") String representativeName, @Param("phone") String phone,
		@Param("businessAddress") String businessAddress, @Param("introduction") String introduction,
		@Param("now") LocalDateTime now);

	@Update("""
		UPDATE moving_company SET business_status = #{status}, updated_at = #{now}
		WHERE id = #{id} AND approval_status = 'APPROVED'
		""")
	int updateBusinessStatus(@Param("id") Long id, @Param("status") PartnerBusinessStatus status,
		@Param("now") LocalDateTime now);

	@Update("""
		UPDATE moving_company
		SET service_status = #{status}, service_status_reason = #{reason}, updated_at = #{now}
		WHERE id = #{id} AND approval_status = 'APPROVED'
		""")
	int updateServiceStatus(@Param("id") Long id, @Param("status") PartnerServiceStatus status,
		@Param("reason") String reason, @Param("now") LocalDateTime now);

	@Select("SELECT COUNT(*) FROM moving_company WHERE approval_status = 'APPROVED' AND service_status = #{status}")
	long countByServiceStatus(PartnerServiceStatus status);

	/** 관리자 목록 조건. 상태를 비우면 작성 중(DRAFT)을 뺀 전체, 검색어는 업체명·사업자등록번호 부분 일치 */
	String REVIEW_WHERE = """
		<where>
		  <choose>
		    <when test="status != null">approval_status = #{status}</when>
		    <otherwise>approval_status &lt;&gt; 'DRAFT'</otherwise>
		  </choose>
		  <if test="q != null">AND (name LIKE CONCAT('%', #{q}, '%') OR business_number LIKE CONCAT('%', #{q}, '%'))</if>
		</where>
		""";

	/** 오래 기다린 신청부터 보여 준다. */
	@Select("<script>SELECT " + COLUMNS + " FROM moving_company " + REVIEW_WHERE
		+ " ORDER BY submitted_at, id LIMIT #{size} OFFSET #{offset}</script>")
	List<MovingCompany> findForReview(@Param("status") PartnerApprovalStatus status, @Param("q") String q,
		@Param("size") int size, @Param("offset") long offset);

	@Select("<script>SELECT COUNT(*) FROM moving_company " + REVIEW_WHERE + "</script>")
	long countForReview(@Param("status") PartnerApprovalStatus status, @Param("q") String q);

	default long countForReview(PartnerApprovalStatus status) {
		return countForReview(status, null);
	}

	/** 등록 업체(승인 완료) 목록. 이용 상태로 거르고 업체명·사업자등록번호로 찾는다. 최근 승인 순 */
	String PARTNER_WHERE = """
		<where>
		  approval_status = 'APPROVED'
		  <if test="status != null">AND service_status = #{status}</if>
		  <if test="q != null">AND (name LIKE CONCAT('%', #{q}, '%') OR business_number LIKE CONCAT('%', #{q}, '%'))</if>
		</where>
		""";

	@Select("<script>SELECT " + COLUMNS + " FROM moving_company " + PARTNER_WHERE
		+ " ORDER BY reviewed_at DESC, id DESC LIMIT #{size} OFFSET #{offset}</script>")
	List<MovingCompany> findPartners(@Param("status") PartnerServiceStatus status, @Param("q") String q,
		@Param("size") int size, @Param("offset") long offset);

	@Select("<script>SELECT COUNT(*) FROM moving_company " + PARTNER_WHERE + "</script>")
	long countPartners(@Param("status") PartnerServiceStatus status, @Param("q") String q);
}
