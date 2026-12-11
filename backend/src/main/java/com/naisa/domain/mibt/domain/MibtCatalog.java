package com.naisa.domain.mibt.domain;

import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class MibtCatalog {
	public static final String SCORING_VERSION = "score-v1";
	public static final String TYPE_VERSION = "mibt-types-v1";

	private final Map<MibtMode, List<MibtQuestion>> questions = new EnumMap<>(MibtMode.class);
	private final Map<String, MibtType> types = new LinkedHashMap<>();

	public MibtCatalog(ObjectMapper objectMapper) {
		questions.put(MibtMode.QUICK, read(objectMapper, "mibt/quick-v1.json", new TypeReference<>() { }));
		questions.put(MibtMode.DETAILED,
			read(objectMapper, "mibt/detailed-v1.json", new TypeReference<>() { }));
		List<MibtType> loadedTypes = read(objectMapper, "mibt/types-v1.json", new TypeReference<>() { });
		loadedTypes.forEach(type -> types.put(type.id(), type));
	}

	public List<MibtQuestion> questions(MibtMode mode) {
		return questions.get(mode);
	}

	public MibtType type(String id) {
		MibtType type = types.get(id);
		if (type == null) {
			throw new IllegalArgumentException("알 수 없는 MIBT 유형입니다.");
		}
		return type;
	}

	public List<String> typeIds() {
		return List.copyOf(types.keySet());
	}

	private static <T> T read(ObjectMapper objectMapper, String path, TypeReference<T> type) {
		try (InputStream input = new ClassPathResource(path).getInputStream()) {
			return objectMapper.readValue(input, type);
		} catch (IOException exception) {
			throw new IllegalStateException("MIBT 카탈로그를 읽을 수 없습니다: " + path, exception);
		}
	}
}
