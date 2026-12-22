package com.naisa.domain.knowledge.service;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 임베딩을 쓸 수 없을 때의 대체 검색. 한국어는 띄어쓰기·조사가 들쭉날쭉해 단어 대신 두 글자 묶음(bigram)을 비교한다.
 * 점수 = 질문의 bigram 중 조각에 있는 것들의 IDF 합 / 질문 bigram IDF 합 (0~1).
 */
final class KeywordScorer {
	private final List<Set<String>> documents;
	private final Map<String, Double> idf = new HashMap<>();

	KeywordScorer(List<String> texts) {
		this.documents = texts.stream().map(KeywordScorer::bigrams).toList();
		Map<String, Integer> frequency = new HashMap<>();
		documents.forEach(grams -> grams.forEach(gram -> frequency.merge(gram, 1, Integer::sum)));
		int total = documents.size();
		frequency.forEach((gram, count) -> idf.put(gram, Math.log(1 + (double) total / count)));
	}

	double score(String query, int index) {
		Set<String> grams = bigrams(query);
		double all = 0, hit = 0;
		Set<String> document = documents.get(index);
		for (String gram : grams) {
			double weight = idf.getOrDefault(gram, 0.0);
			all += weight;
			if (document.contains(gram)) hit += weight;
		}
		return all == 0 ? 0 : hit / all;
	}

	static Set<String> bigrams(String text) {
		String normalized = text.toLowerCase().replaceAll("[^\\p{L}\\p{N}]", "");
		Set<String> grams = new HashSet<>();
		for (int i = 0; i + 2 <= normalized.length(); i++) grams.add(normalized.substring(i, i + 2));
		return grams;
	}
}
