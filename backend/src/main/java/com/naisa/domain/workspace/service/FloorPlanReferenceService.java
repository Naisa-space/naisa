package com.naisa.domain.workspace.service;

import java.util.HashSet;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.workspace.repository.LayoutVersionRepository;
import com.naisa.domain.workspace.repository.WorkspaceDocumentRepository;

import lombok.RequiredArgsConstructor;

/** 워크스페이스가 가리키는 평면도 이미지. 이미지 정리에서 지우면 안 되는 이미지를 찾는다. */
@Service
@RequiredArgsConstructor
public class FloorPlanReferenceService {
	private final WorkspaceDocumentRepository documentRepository;
	private final LayoutVersionRepository versionRepository;
	private final ObjectMapper objectMapper;

	/** 지금 페이지와 남아 있는 모든 버전 기록이 가리키는 이미지 ID. 버전을 되돌리면 다시 쓰기 때문이다. */
	@Transactional(readOnly = true)
	public Set<String> findReferencedImageIds(Long projectId) {
		Set<String> ids = new HashSet<>();
		documentRepository.find(projectId).ifPresent(document -> collect(document.pages(), ids));
		versionRepository.findAllPages(projectId).forEach(pages -> collect(pages, ids));
		return ids;
	}

	private void collect(String pages, Set<String> ids) {
		JsonNode root = objectMapper.readTree(pages);
		if (!root.isArray()) {
			return;
		}
		for (JsonNode page : root) {
			JsonNode imageId = page.path("floorPlan").path("imageId");
			if (imageId.isString()) {
				// 화면은 소문자 UUID를 쓰지만, 저장한 ID와 비교할 때 대소문자 때문에 지우지 않도록 맞춘다.
				ids.add(imageId.stringValue().toLowerCase());
			}
		}
	}
}
