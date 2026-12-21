package com.naisa.domain.mibt.domain;

import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Component
public class MibtCatalog {
	public static final String SCORING_VERSION = "score-v2";
	public static final String TYPE_VERSION = "mibt-types-v1";

	private final Map<MibtMode, List<MibtQuestion>> questions = new EnumMap<>(MibtMode.class);
	private final Map<String, MibtType> types = new LinkedHashMap<>();
	private final ObjectMapper objectMapper;
	private final Map<String, List<String>> materials;

	public MibtCatalog(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
		questions.put(MibtMode.QUICK, read(objectMapper, "mibt/quick-v1.json", new TypeReference<>() { }));
		questions.put(MibtMode.DETAILED,
			read(objectMapper, "mibt/detailed-v2.json", new TypeReference<>() { }));
		List<MibtType> loadedTypes = read(objectMapper, "mibt/types-v1.json", new TypeReference<>() { });
		loadedTypes.forEach(type -> types.put(type.id(), type));
		materials = read(objectMapper, "mibt/materials-v1.json", new TypeReference<>() { });
		questions.forEach((mode, set) -> validate(mode, set));
	}

	public List<String> materials(String typeId) {
		return materials.get(typeId);
	}

	public String imageUrl(String image, String scoringVersion) {
		return "/mibt/images/" + (SCORING_VERSION.equals(scoringVersion) ? "v2/" : "")
			+ image.substring("images/".length());
	}

	public String storeScores(Map<String, BigDecimal> scores) {
		return objectMapper.writeValueAsString(scores);
	}

	public Map<String, BigDecimal> scores(String json) {
		return json == null ? Map.of() : objectMapper.readValue(json, new TypeReference<>() { });
	}

	private void validate(MibtMode mode, List<MibtQuestion> set) {
		if (set.size() != (mode == MibtMode.QUICK ? 10 : 30)
			|| set.stream().map(MibtQuestion::id).distinct().count() != set.size() || types.size() != 12) {
			throw new IllegalStateException("MIBT 카탈로그 문항 수 또는 ID 오류");
		}
		for (var question : set) {
			if (question.options().size() != 4
				|| question.options().stream().map(MibtQuestion.Option::id).distinct().count() != 4) {
				throw new IllegalStateException("MIBT 선택지 ID 오류: " + question.id());
			}
			for (var option : question.options()) {
				if (!option.id().startsWith(question.id() + "_") || option.weights().isEmpty()
					|| !types.keySet().containsAll(option.weights().keySet())
					|| option.weights().values().stream().anyMatch(weight -> weight <= 0)
					|| (question.mode() == MibtQuestion.DisplayMode.IMAGE && option.image() == null)) {
					throw new IllegalStateException("MIBT 선택지 데이터 오류: " + option.id());
				}
			}
		}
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
