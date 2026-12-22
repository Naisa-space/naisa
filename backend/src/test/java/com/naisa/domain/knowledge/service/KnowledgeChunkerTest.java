package com.naisa.domain.knowledge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import com.naisa.domain.knowledge.domain.KnowledgeChunk;

class KnowledgeChunkerTest {

	@Test
	void splitsByLevelTwoHeadingsAndKeepsFrontMatter() {
		String markdown = """
			---
			id: 99_sample
			title: 예시 문서
			category: fengshui
			kind: fact
			sources:
			  - https://example.com/a
			tags: [배산임수, 남향]
			---

			# 예시 문서

			## 첫째

			첫 섹션 본문.

			## 둘째

			둘째 본문
			여러 줄.
			""";
		List<KnowledgeChunk> chunks = KnowledgeChunker.split(markdown);

		assertThat(chunks).extracting(KnowledgeChunk::section).containsExactly("첫째", "둘째");
		assertThat(chunks.get(1).body()).isEqualTo("둘째 본문\n여러 줄.");
		assertThat(chunks.getFirst().docId()).isEqualTo("99_sample");
		assertThat(chunks.getFirst().tags()).containsExactly("배산임수", "남향");
		assertThat(chunks.getFirst().sources()).containsExactly("https://example.com/a");
		assertThat(chunks.getFirst().embeddingText()).startsWith("예시 문서 > 첫째\n");
	}

	@Test
	void rejectsDocumentWithoutFrontMatter() {
		assertThatThrownBy(() -> KnowledgeChunker.split("# 제목\n\n## 섹션\n본문"))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void everyShippedDocumentFollowsTheChunkRules() throws IOException {
		Resource[] resources = new PathMatchingResourcePatternResolver().getResources("classpath:knowledge/*.md");
		assertThat(resources).hasSize(11);
		Set<String> keys = new HashSet<>();
		int total = 0;
		for (Resource resource : resources) {
			String markdown = resource.getContentAsString(StandardCharsets.UTF_8);
			List<KnowledgeChunk> chunks = KnowledgeChunker.split(markdown);
			long headings = markdown.lines().filter(line -> line.startsWith("## ")).count();
			assertThat(chunks).as(resource.getFilename()).hasSize((int) headings);
			for (KnowledgeChunk chunk : chunks) {
				assertThat(keys.add(chunk.key())).as("섹션 키 중복: " + chunk.key()).isTrue();
				assertThat(chunk.body().length()).as(chunk.key()).isBetween(40, 600);
				if (!"policy".equals(chunk.category())) assertThat(chunk.sources()).as(chunk.key()).isNotEmpty();
			}
			total += chunks.size();
		}
		assertThat(total).isGreaterThan(40);
	}
}
