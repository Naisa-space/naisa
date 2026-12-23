package com.naisa.domain.floorplan.service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.naisa.domain.floorplan.domain.PlanImageFile;
import com.naisa.domain.floorplan.domain.StoredPlanImage;
import com.naisa.domain.floorplan.repository.FloorPlanImageRepository;
import com.naisa.domain.floorplan.repository.FloorPlanImageRepository.NewFile;
import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;
import com.naisa.global.storage.FileStorage;

import lombok.RequiredArgsConstructor;

/**
 * 공동 편집 워크스페이스의 평면도 이미지. 이미지 ID는 화면이 만든 UUID라 같은 ID로 다시 올려도 한 번만 저장한다.
 * 파일을 먼저 저장소에 쓰고 DB에 기록한다. 기록하지 못하면 쓴 파일을 지운다.
 */
@Service
@RequiredArgsConstructor
public class FloorPlanImageService {

	private final ProjectService projectService;
	private final FloorPlanImageRepository imageRepository;
	private final FileStorage storage;
	private final TransactionTemplate transaction;

	/** @return 저장한 이미지. 같은 내용이 이미 있으면 그것을 돌려준다. */
	public StoredPlanImage upload(Long projectId, Long userId, String imageId, byte[] content) {
		if (projectService.getProject(projectId, userId).role() == ProjectRole.VIEWER) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "보기 권한으로는 평면도를 올릴 수 없습니다.");
		}
		String id = normalizeId(imageId);
		PlanImageFile file = PlanImageFile.inspect(content);
		byte[] hash = sha256(content);
		StoredPlanImage existing = imageRepository.find(projectId, id).orElse(null);
		if (existing != null) {
			requireSame(existing, hash);
			// 다시 올렸으면 페이지에 등록하기 전에 정리되지 않도록 올린 시각을 고친다. 그사이 정리됐으면 새로 저장한다.
			if (imageRepository.touch(projectId, id, now()) > 0) {
				return existing;
			}
		}

		String key = "floor-plans/%d/%s.%s".formatted(projectId, UUID.randomUUID(), file.extension());
		storage.write(key, content);
		try {
			transaction.executeWithoutResult(status -> {
				NewFile row = new NewFile(storage.type(), key, file.mimeType(), content.length, hash, now());
				imageRepository.insertFile(row);
				imageRepository.insertImage(projectId, id, row.id, file.width(), file.height(), userId, now());
			});
		} catch (DuplicateKeyException exception) {
			// 같은 ID를 동시에 올렸다. 먼저 저장한 쪽을 남긴다.
			storage.delete(key);
			return requireSame(imageRepository.find(projectId, id).orElseThrow(() -> exception), hash);
		} catch (RuntimeException exception) {
			storage.delete(key);
			throw exception;
		}
		return imageRepository.find(projectId, id).orElseThrow();
	}

	/** 참여자 누구나 받는다. */
	public PlanImageContent download(Long projectId, Long userId, String imageId) {
		projectService.getProject(projectId, userId);
		return readStored(projectId, imageId);
	}

	/** 문의 서비스가 관리자·연결·저장 문서의 이미지 참조를 확인한 후 사용한다. */
	public PlanImageContent readForInquiry(Long projectId, String imageId) {
		if (!projectService.isActiveProject(projectId)) throw new BusinessException(ErrorCode.PROJECT_NOT_FOUND);
		return readStored(projectId, imageId);
	}

	private PlanImageContent readStored(Long projectId, String imageId) {
		StoredPlanImage image = imageRepository.find(projectId, normalizeId(imageId))
			.orElseThrow(() -> new BusinessException(ErrorCode.FLOOR_PLAN_IMAGE_NOT_FOUND));
		if (!image.storageType().equals(storage.type())) {
			throw new IllegalStateException("지원하지 않는 저장소입니다: " + image.storageType());
		}
		byte[] content = storage.read(image.objectKey())
			.orElseThrow(() -> new BusinessException(ErrorCode.FLOOR_PLAN_IMAGE_NOT_FOUND,
				"평면도 이미지 파일이 없습니다. 평면도를 다시 등록해 주세요."));
		return new PlanImageContent(image, content);
	}

	private static StoredPlanImage requireSame(StoredPlanImage existing, byte[] hash) {
		if (!Arrays.equals(existing.fileHash(), hash)) {
			throw new BusinessException(ErrorCode.FLOOR_PLAN_IMAGE_CONFLICT);
		}
		return existing;
	}

	/** 화면이 만든 UUID만 받는다. 대소문자가 달라도 같은 이미지다. */
	private static String normalizeId(String imageId) {
		try {
			UUID uuid = UUID.fromString(imageId);
			String normalized = uuid.toString();
			if (!normalized.equalsIgnoreCase(imageId)) {
				throw new IllegalArgumentException();
			}
			return normalized;
		} catch (IllegalArgumentException exception) {
			throw new BusinessException(ErrorCode.FLOOR_PLAN_IMAGE_NOT_FOUND);
		}
	}

	private static byte[] sha256(byte[] content) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(content);
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException(exception);
		}
	}

	private static LocalDateTime now() {
		return LocalDateTime.now(ZoneOffset.UTC);
	}

	public record PlanImageContent(StoredPlanImage image, byte[] content) {
	}
}
