package com.naisa.domain.chat.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.chat.domain.ChatConversation;

@Mapper
public interface ChatConversationRepository {
	@Insert("""
		INSERT INTO ai_conversation (project_id, user_id, title, created_at, updated_at)
		VALUES (#{projectId}, #{userId}, #{title}, #{createdAt}, #{updatedAt})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "id")
	void insert(ChatConversation conversation);

	@Select("""
		SELECT id, project_id, user_id, title, created_at, updated_at
		FROM ai_conversation
		WHERE id = #{id} AND project_id = #{projectId} AND user_id = #{userId}
		""")
	Optional<ChatConversation> findOwned(@Param("id") Long id, @Param("projectId") Long projectId,
		@Param("userId") Long userId);

	@Select("""
		SELECT id, project_id, user_id, title, created_at, updated_at
		FROM ai_conversation
		WHERE id = #{id} AND project_id = #{projectId} AND user_id = #{userId}
		FOR UPDATE
		""")
	Optional<ChatConversation> lockOwned(@Param("id") Long id, @Param("projectId") Long projectId,
		@Param("userId") Long userId);

	@Select("""
		SELECT id, project_id, user_id, title, created_at, updated_at
		FROM ai_conversation
		WHERE project_id = #{projectId} AND user_id = #{userId}
		ORDER BY updated_at DESC, id DESC LIMIT #{limit} OFFSET #{offset}
		""")
	List<ChatConversation> findOwnedPage(@Param("projectId") Long projectId, @Param("userId") Long userId,
		@Param("limit") int limit, @Param("offset") long offset);

	@Select("SELECT COUNT(*) FROM ai_conversation WHERE project_id = #{projectId} AND user_id = #{userId}")
	long countOwned(@Param("projectId") Long projectId, @Param("userId") Long userId);

	@Update("""
		UPDATE ai_conversation SET title = CASE WHEN title = '새 대화' THEN #{title} ELSE title END,
			updated_at = #{updatedAt}
		WHERE id = #{id} AND project_id = #{projectId} AND user_id = #{userId}
		""")
	int touch(@Param("id") Long id, @Param("projectId") Long projectId, @Param("userId") Long userId,
		@Param("title") String title, @Param("updatedAt") LocalDateTime updatedAt);
}
