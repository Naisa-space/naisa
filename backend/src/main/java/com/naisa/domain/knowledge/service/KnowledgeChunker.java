package com.naisa.domain.knowledge.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.naisa.domain.knowledge.domain.KnowledgeChunk;

/**
 * 지식 문서(Markdown)를 '## 제목' 단위로 나눈다.
 * 문서 규칙(docs/rag/README.md): 맨 위 front matter, '# 제목' 하나, 스스로 읽히는 '## ' 섹션들.
 */
public final class KnowledgeChunker {
	private KnowledgeChunker() { }

	public static List<KnowledgeChunk> split(String markdown) {
		String text = markdown.replace("\r\n", "\n");
		if (!text.startsWith("---\n")) throw new IllegalArgumentException("front matter가 없습니다.");
		int end = text.indexOf("\n---\n", 4);
		if (end < 0) throw new IllegalArgumentException("front matter가 닫히지 않았습니다.");
		FrontMatter meta = FrontMatter.parse(text.substring(4, end));
		String content = text.substring(end + 5);

		List<KnowledgeChunk> chunks = new ArrayList<>();
		String section = null;
		StringBuilder body = new StringBuilder();
		for (String line : content.split("\n", -1)) {
			if (line.startsWith("## ")) {
				add(chunks, meta, section, body);
				section = line.substring(3).trim();
				body.setLength(0);
			}
			else if (section != null && !line.startsWith("# ")) {
				body.append(line).append('\n');
			}
		}
		add(chunks, meta, section, body);
		return chunks;
	}

	private static void add(List<KnowledgeChunk> chunks, FrontMatter meta, String section, StringBuilder body) {
		if (section == null) return;
		String trimmed = body.toString().strip();
		if (trimmed.isEmpty()) return;
		chunks.add(new KnowledgeChunk(meta.id, meta.title, meta.category, section, trimmed, meta.tags, meta.sources));
	}

	/** 문서에서 쓰는 형태(key: value, key: [a, b], 들여쓴 - 목록)만 읽는다. */
	private record FrontMatter(String id, String title, String category, List<String> tags, List<String> sources) {
		static FrontMatter parse(String block) {
			String id = null, title = null, category = null;
			List<String> tags = List.of();
			List<String> sources = new ArrayList<>();
			String listKey = null;
			for (String line : block.split("\n")) {
				if (line.startsWith("  - ") && "sources".equals(listKey)) {
					sources.add(line.substring(4).trim());
					continue;
				}
				int colon = line.indexOf(':');
				if (colon < 0) continue;
				String key = line.substring(0, colon).trim();
				String value = line.substring(colon + 1).trim();
				listKey = value.isEmpty() ? key : null;
				switch (key) {
					case "id" -> id = value;
					case "title" -> title = value;
					case "category" -> category = value;
					case "tags" -> tags = value.startsWith("[") && value.endsWith("]")
						? Arrays.stream(value.substring(1, value.length() - 1).split(","))
							.map(String::trim).filter(tag -> !tag.isEmpty()).toList()
						: List.of();
					default -> { }
				}
			}
			if (id == null || title == null) throw new IllegalArgumentException("front matter에 id·title이 없습니다.");
			return new FrontMatter(id, title, category == null ? "" : category, tags, List.copyOf(sources));
		}
	}
}
