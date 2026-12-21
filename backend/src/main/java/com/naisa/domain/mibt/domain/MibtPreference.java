package com.naisa.domain.mibt.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Stored scores and immutable, versioned recommendations; never rescore a historical result. */
public record MibtPreference(List<TypeRecommendation> primaryTypes, List<TypeRecommendation> secondaryTypes,
	Map<String, BigDecimal> scores, List<TypeRecommendation> types) {

	public static MibtPreference from(MibtResult result, MibtCatalog catalog) {
		List<TypeRecommendation> types = catalog.typeIds().stream()
			.map(id -> TypeRecommendation.from(catalog.type(id), catalog, result.getScoringVersion())).toList();
		return new MibtPreference(csv(result.getTiedTypes()).stream()
			.map(id -> find(types, id)).toList(), csv(result.getNearbyTypes()).stream()
			.map(id -> find(types, id)).toList(), catalog.scores(result.getScoresJson()), types);
	}

	private static TypeRecommendation find(List<TypeRecommendation> types, String id) {
		return types.stream().filter(type -> type.id().equals(id)).findFirst().orElseThrow();
	}

	private static List<String> csv(String value) {
		return value == null || value.isBlank() ? List.of() : List.of(value.split(","));
	}

	public record TypeRecommendation(String id, String name, String description, String style,
		List<String> keywords, List<String> colors, List<String> materials, String imageUrl) {
		public static TypeRecommendation from(MibtType type, MibtCatalog catalog, String scoringVersion) {
			return new TypeRecommendation(type.id(), type.name(), type.description(), type.style(), type.keywords(),
				type.colors(), catalog.materials(type.id()), catalog.imageUrl(type.image(), scoringVersion));
		}
	}
}
