package com.naisa.domain.knowledge.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.naisa.domain.knowledge.repository.KnowledgeEmbeddingRepository;

class InMemoryEmbeddingRepository implements KnowledgeEmbeddingRepository {
	final Map<String, String> rows = new ConcurrentHashMap<>();

	@Override
	public List<StoredEmbedding> findByModel(String model) {
		List<StoredEmbedding> result = new ArrayList<>();
		rows.forEach((key, vector) -> {
			if (key.startsWith(model + "|")) result.add(new StoredEmbedding(key.substring(model.length() + 1), vector));
		});
		return result;
	}

	@Override
	public int insertIfAbsent(String contentHash, String model, int dimensions, String vector, LocalDateTime createdAt) {
		return rows.putIfAbsent(model + "|" + contentHash, vector) == null ? 1 : 0;
	}
}
