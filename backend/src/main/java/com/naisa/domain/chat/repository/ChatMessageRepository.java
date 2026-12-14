package com.naisa.domain.chat.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.chat.domain.ChatMessage;

@Mapper
public interface ChatMessageRepository {
	@Insert("""
		INSERT INTO ai_message (conversation_id, role, status, request_id, reply_to_message_id,
			content, input_tokens, output_tokens, created_at)
		VALUES (#{conversationId}, #{role}, #{status}, #{requestId}, #{replyToMessageId},
			#{content}, #{inputTokens}, #{outputTokens}, #{createdAt})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "id")
	void insert(ChatMessage message);

	@Select("""
		SELECT id, conversation_id, role, status, request_id, reply_to_message_id,
			content, input_tokens, output_tokens, created_at
		FROM ai_message WHERE conversation_id = #{conversationId}
		ORDER BY created_at ASC, id ASC LIMIT #{limit} OFFSET #{offset}
		""")
	List<ChatMessage> findPage(@Param("conversationId") Long conversationId, @Param("limit") int limit,
		@Param("offset") long offset);

	@Select("SELECT COUNT(*) FROM ai_message WHERE conversation_id = #{conversationId}")
	long count(@Param("conversationId") Long conversationId);

	@Select("""
		SELECT id, conversation_id, role, status, request_id, reply_to_message_id,
			content, input_tokens, output_tokens, created_at
		FROM ai_message
		WHERE conversation_id = #{conversationId} AND request_id = #{requestId} AND role = #{role}
		""")
	java.util.Optional<ChatMessage> findByRequest(@Param("conversationId") Long conversationId,
		@Param("requestId") String requestId, @Param("role") String role);

	@Select("""
		SELECT COUNT(*) FROM ai_message
		WHERE conversation_id = #{conversationId} AND role = 'USER' AND status = 'PROCESSING'
		""")
	long countProcessing(@Param("conversationId") Long conversationId);

	@Update("""
		UPDATE ai_message SET status = 'FAILED'
		WHERE conversation_id = #{conversationId} AND role = 'USER' AND status = 'PROCESSING'
			AND created_at < #{staleBefore}
		""")
	int failStaleProcessing(@Param("conversationId") Long conversationId,
		@Param("staleBefore") LocalDateTime staleBefore);

	@Update("""
		UPDATE ai_message SET status = #{next}
		WHERE id = #{id} AND status = #{expected}
		""")
	int changeStatus(@Param("id") Long id, @Param("expected") String expected, @Param("next") String next);

	@Select("""
		SELECT * FROM (
			SELECT id, conversation_id, role, status, request_id, reply_to_message_id,
				content, input_tokens, output_tokens, created_at
			FROM ai_message
			WHERE conversation_id = #{conversationId} AND id <= #{throughMessageId}
				AND (status = 'COMPLETED' OR id = #{throughMessageId})
			ORDER BY created_at DESC, id DESC LIMIT #{limit}
		) recent ORDER BY created_at ASC, id ASC
		""")
	List<ChatMessage> findRecentThrough(@Param("conversationId") Long conversationId,
		@Param("throughMessageId") Long throughMessageId, @Param("limit") int limit);
}
