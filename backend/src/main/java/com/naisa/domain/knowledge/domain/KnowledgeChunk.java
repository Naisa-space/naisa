package com.naisa.domain.knowledge.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/**
 * 지식 문서의 '## 제목' 하나에 해당하는 조각.
 *
 * @param docId    문서 front matter의 id (예: 05_bibo)
 * @param title    문서 제목
 * @param category fengshui · saju · indoor · policy
 * @param section  '## ' 제목
 * @param body     섹션 본문
 * @param tags     문서 태그
 * @param sources  문서 출처 URL
 */
public record KnowledgeChunk(String docId, String title, String category, String section, String body,
	List<String> tags, List<String> sources) {

	/** 검색 키. 같은 문서 안에서 섹션 제목은 겹치지 않는다. */
	public String key() {
		return docId + "#" + section;
	}

	/** 임베딩에 넣는 글. 섹션만 떼어 보면 무엇에 대한 글인지 모를 수 있어 문서 제목을 앞에 붙인다. */
	public String embeddingText() {
		return title + " > " + section + "\n" + body;
	}

	/** 임베딩 재사용 여부를 가르는 해시. 글이 한 글자라도 바뀌면 다시 임베딩한다. */
	public String contentHash() {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(embeddingText().getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException(exception);
		}
	}
}
