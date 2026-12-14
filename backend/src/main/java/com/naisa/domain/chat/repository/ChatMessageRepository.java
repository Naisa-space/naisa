package com.naisa.domain.chat.repository;

import java.util.List;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.naisa.domain.chat.domain.ChatMessage;

@Mapper
public interface ChatMessageRepository {
	@Insert("""
		INSERT INTO ai_message (conversation_id, role, status, content, input_tokens, output_tokens, created_at)
		VALUES (#{conversationId}, #{role}, #{status}, #{content}, #{inputTokens}, #{outputTokens}, #{createdAt})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "id")
	void insert(ChatMessage message);

	@Select("""
		SELECT id, conversation_id, role, status, content, input_tokens, output_tokens, created_at
		FROM ai_message WHERE conversation_id = #{conversationId}
		ORDER BY created_at ASC, id ASC LIMIT #{limit} OFFSET #{offset}
		""")
	List<ChatMessage> findPage(@Param("conversationId") Long conversationId, @Param("limit") int limit,
		@Param("offset") long offset);

	@Select("SELECT COUNT(*) FROM ai_message WHERE conversation_id = #{conversationId}")
	long count(@Param("conversationId") Long conversationId);

	@Select("""
		SELECT * FROM (
			SELECT id, conversation_id, role, status, content, input_tokens, output_tokens, created_at
			FROM ai_message WHERE conversation_id = #{conversationId} AND status = 'COMPLETED'
			ORDER BY created_at DESC, id DESC LIMIT #{limit}
		) recent ORDER BY created_at ASC, id ASC
		""")
	List<ChatMessage> findRecentCompleted(@Param("conversationId") Long conversationId, @Param("limit") int limit);
}
