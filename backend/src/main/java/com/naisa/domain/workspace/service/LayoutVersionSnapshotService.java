package com.naisa.domain.workspace.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.JsonNode;

import com.naisa.domain.workspace.domain.LayoutVersion;
import com.naisa.domain.workspace.domain.WorkspaceDocument;
import com.naisa.domain.workspace.repository.LayoutVersionRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/** 공유 도메인에 저장 버전의 내부 저장 형식을 노출하지 않는 workspace 공개 서비스. */
@Service
@RequiredArgsConstructor
public class LayoutVersionSnapshotService {

	private final LayoutVersionRepository versionRepository;

	@Transactional(readOnly = true)
	public void requireSavedVersion(Long projectId, Long versionId) {
		versionRepository.find(projectId, versionId)
			.orElseThrow(() -> new BusinessException(ErrorCode.VERSION_NOT_FOUND));
	}

	@Transactional(readOnly = true)
	public SharedSnapshot getSharedSnapshot(Long projectId, Long versionId) {
		LayoutVersion version = versionRepository.findShareVersion(projectId, versionId)
			.orElseThrow(() -> new BusinessException(ErrorCode.SHARE_NOT_FOUND));
		String pages = versionRepository.findSharePages(projectId, versionId)
			.orElseThrow(() -> new BusinessException(ErrorCode.SHARE_NOT_FOUND));
		return new SharedSnapshot(version, WorkspaceDocument.parse(pages).pages());
	}

	public record SharedSnapshot(LayoutVersion version, JsonNode pages) {
	}
}
