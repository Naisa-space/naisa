package com.naisa.domain.knowledge.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface KnowledgeEmbeddingRepository {
	@Select("SELECT content_hash, vector FROM knowledge_embedding WHERE model = #{model}")
	List<StoredEmbedding> findByModel(@Param("model") String model);

	/**
	 * 같은 키가 이미 있으면(다른 서버가 먼저 저장) 무시하고 0을 돌려준다.
	 * "없으면 넣기"를 SELECT 뒤 INSERT로 나누면 동시에 실행될 때 둘 다 없다고 보고 기본 키 충돌이 난다.
	 * INSERT IGNORE는 기본 키 검사와 삽입을 한 문장 안에서 처리한다.
	 */
	@Insert("""
		INSERT IGNORE INTO knowledge_embedding (content_hash, model, dimensions, vector, created_at)
		VALUES (#{contentHash}, #{model}, #{dimensions}, #{vector}, #{createdAt})
		""")
	int insertIfAbsent(@Param("contentHash") String contentHash, @Param("model") String model,
		@Param("dimensions") int dimensions, @Param("vector") String vector, @Param("createdAt") LocalDateTime createdAt);

	record StoredEmbedding(String contentHash, String vector) { }
}
