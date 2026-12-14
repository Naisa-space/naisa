package com.naisa.domain.workspace.service;

import java.util.HashSet;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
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

	/**
	 * 지금 페이지와 남아 있는 모든 버전 기록이 가리키는 이미지 ID. 버전을 되돌리면 다시 쓰기 때문이다.
	 *
	 * <p>편집과 같은 배치 문서 잠금을 잡는다. 부른 트랜잭션이 끝날 때까지 편집이 기다리므로, 그 안에서 지운
	 * 이미지를 그사이 페이지가 다시 가리키는 일이 없다. 버전 기록은 편집과 같은 트랜잭션에서 남는다.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public Set<String> lockAndFindReferencedImageIds(Long projectId) {
		Set<String> ids = new HashSet<>();
		documentRepository.findForUpdate(projectId).ifPresent(document -> collect(document.pages(), ids));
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
