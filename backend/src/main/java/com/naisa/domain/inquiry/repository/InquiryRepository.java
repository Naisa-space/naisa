package com.naisa.domain.inquiry.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.inquiry.domain.Inquiry;
import com.naisa.domain.inquiry.domain.InquiryCategory;
import com.naisa.domain.inquiry.domain.InquiryStatus;

/** 문의·피드백 */
@Mapper
public interface InquiryRepository {

	/** {@link Inquiry}의 항목 순서와 같아야 한다. */
	String SELECT = "SELECT q.id, q.user_id, u.display_name AS user_name, q.category, q.title, q.content, q.email, "
		+ "q.status, q.admin_memo, q.handled_at, q.created_at, q.workspace_id, "
		+ "EXISTS(SELECT 1 FROM move_project p WHERE p.id = q.workspace_id AND p.deleted_at IS NULL) AS workspace_available, "
		+ "(SELECT COUNT(*) FROM inquiry_photo ph WHERE ph.inquiry_id = q.id) AS photo_count "
		+ "FROM inquiry q LEFT JOIN app_user u ON u.id = q.user_id ";

	@Insert("""
		INSERT INTO inquiry (user_id, category, title, content, email, client_hash, created_at, workspace_id)
		VALUES (#{row.userId}, #{row.category}, #{row.title}, #{row.content}, #{row.email}, #{row.clientHash}, #{row.now}, #{row.workspaceId})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "row.id", keyColumn = "id")
	int insert(@Param("row") NewInquiry row);

	/** 같은 사람이 since 뒤에 보낸 문의 수 */
	@Select("SELECT COUNT(*) FROM inquiry WHERE client_hash = #{clientHash} AND created_at >= #{since}")
	int countSince(@Param("clientHash") String clientHash, @Param("since") LocalDateTime since);

	@Select(SELECT + "WHERE q.id = #{id}")
	Optional<Inquiry> findById(Long id);

	/** 최근 접수 순 */
	@Select("<script>" + SELECT + "<if test=\"status != null\">WHERE q.status = #{status}</if> "
		+ "ORDER BY q.id DESC LIMIT #{size} OFFSET #{offset}</script>")
	List<Inquiry> findAll(@Param("status") InquiryStatus status, @Param("size") int size, @Param("offset") long offset);

	@Select("<script>SELECT COUNT(*) FROM inquiry q <if test=\"status != null\">WHERE q.status = #{status}</if></script>")
	long count(@Param("status") InquiryStatus status);

	/** 처리 완료면 처리한 사람과 시각을 넘기고, 다시 접수로 돌리면 둘 다 비운다. */
	@Update("""
		UPDATE inquiry SET status = #{status}, admin_memo = #{memo}, handled_by = #{handledBy}, handled_at = #{handledAt}
		WHERE id = #{id}
		""")
	int updateStatus(@Param("id") Long id, @Param("status") InquiryStatus status, @Param("memo") String memo,
		@Param("handledBy") Long handledBy, @Param("handledAt") LocalDateTime handledAt);

	/** 새 문의. 넣은 뒤 {@code id}가 채워진다. */
	final class NewInquiry {
		public Long id;
		public Long userId;
		public Long workspaceId;
		public InquiryCategory category;
		public String title;
		public String content;
		public String email;
		public String clientHash;
		public LocalDateTime now;
	}
}
