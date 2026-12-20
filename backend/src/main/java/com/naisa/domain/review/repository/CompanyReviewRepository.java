package com.naisa.domain.review.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.review.domain.CompanyReview;

/** 이사업체 리뷰. 매칭에서는 리뷰를 쓸 수 있는지 판단할 값만 읽는다. */
@Mapper
public interface CompanyReviewRepository {

	/** {@link CompanyReview}의 항목 순서와 같아야 한다. */
	String SELECT = "SELECT id, match_id, company_id, author_id, rating, content, answer, answered_at, answer_updated_at, "
		+ "created_at, updated_at, hidden_at, hidden_reason FROM company_review ";

	@Select(SELECT + "WHERE match_id = #{matchId}")
	Optional<CompanyReview> findByMatch(Long matchId);

	@Select(SELECT + "WHERE id = #{id}")
	Optional<CompanyReview> findById(Long id);

	/** 관리자가 숨긴 리뷰는 공개 목록과 업체의 받은 리뷰에서 뺀다. */
	String OF_COMPANY = """
		WHERE company_id = #{companyId} AND hidden_at IS NULL
		<if test="answered != null and answered">AND answer IS NOT NULL</if>
		<if test="answered != null and !answered">AND answer IS NULL</if>
		""";

	/** 최근에 쓴 순. answered가 null이면 답변 여부를 가리지 않는다. */
	@Select("<script>" + SELECT + OF_COMPANY + "ORDER BY id DESC LIMIT #{size} OFFSET #{offset}</script>")
	List<CompanyReview> findOfCompany(@Param("companyId") Long companyId, @Param("answered") Boolean answered,
		@Param("size") int size, @Param("offset") long offset);

	@Select("<script>SELECT COUNT(*) FROM company_review " + OF_COMPANY + "</script>")
	long countOfCompany(@Param("companyId") Long companyId, @Param("answered") Boolean answered);

	/** 리뷰를 받은 업체만 답한다. 처음이면 답변 시각을, 고치면 수정 시각을 남긴다. */
	@Update("""
		UPDATE company_review
		SET answer_updated_at = CASE WHEN answered_at IS NULL THEN NULL ELSE #{now} END,
		    answered_at = COALESCE(answered_at, #{now}), answer = #{answer}, answered_by = #{userId}
		WHERE id = #{id} AND company_id = #{companyId} AND hidden_at IS NULL
		""")
	int answer(@Param("id") Long id, @Param("companyId") Long companyId, @Param("answer") String answer,
		@Param("userId") Long userId, @Param("now") LocalDateTime now);

	/** 업체별 공개 리뷰의 평점 합계와 수. 공개 리뷰가 없는 업체는 빠진다. */
	@Select("""
		<script>
		SELECT company_id, SUM(rating) AS total, COUNT(*) AS review_count FROM company_review
		WHERE hidden_at IS NULL AND company_id IN
		<foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
		GROUP BY company_id
		</script>
		""")
	List<RatingRow> sumRatings(@Param("ids") List<Long> ids);

	record RatingRow(Long companyId, long total, long reviewCount) {
	}

	/** 리뷰 대상이 되는 실제 매칭. 프로젝트 ID를 조건에 넣어 남의 매칭에 닿지 않게 한다. */
	@Select("""
		SELECT o.company_id, c.manager_id, m.state = 'COMPLETED' AS completed
		FROM moving_match m JOIN quote_offer o ON o.id = m.offer_id JOIN moving_company c ON c.id = o.company_id
		WHERE m.id = #{matchId} AND m.project_id = #{projectId}
		""")
	Optional<ReviewedMatch> findMatch(@Param("projectId") Long projectId, @Param("matchId") Long matchId);

	record ReviewedMatch(Long companyId, Long managerId, boolean completed) {
	}

	@Insert("""
		INSERT INTO company_review (match_id, company_id, author_id, rating, content, created_at)
		VALUES (#{row.matchId}, #{row.companyId}, #{row.authorId}, #{row.rating}, #{row.content}, #{row.now})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "row.id", keyColumn = "id")
	int insert(@Param("row") NewReview row);

	/** 작성자만 고친다. 그 사이 지워졌거나 숨겨졌으면 0행이다. 업체 답변은 그대로 둔다. */
	@Update("UPDATE company_review SET rating = #{rating}, content = #{content}, updated_at = #{now} "
		+ "WHERE id = #{id} AND author_id = #{authorId} AND hidden_at IS NULL")
	int update(@Param("id") Long id, @Param("authorId") Long authorId, @Param("rating") int rating,
		@Param("content") String content, @Param("now") LocalDateTime now);

	/** 관리자가 숨긴다. 이미 숨겼으면 0행이라 처음 사유와 시각이 남는다. */
	@Update("UPDATE company_review SET hidden_at = #{now}, hidden_by = #{adminId}, hidden_reason = #{reason} "
		+ "WHERE id = #{id} AND hidden_at IS NULL")
	int hide(@Param("id") Long id, @Param("adminId") Long adminId, @Param("reason") String reason,
		@Param("now") LocalDateTime now);

	/** 숨긴 리뷰는 처리 근거라 작성자도 지우지 못한다. */
	@Delete("DELETE FROM company_review WHERE id = #{id} AND author_id = #{authorId} AND hidden_at IS NULL")
	int delete(@Param("id") Long id, @Param("authorId") Long authorId);

	/** 새 리뷰. 넣은 뒤 {@code id}가 채워진다. */
	final class NewReview {
		public Long id;
		public Long matchId;
		public Long companyId;
		public Long authorId;
		public int rating;
		public String content;
		public LocalDateTime now;
	}
}
