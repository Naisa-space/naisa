package com.naisa.domain.floorplan.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.naisa.domain.floorplan.repository.FloorPlanImageRepository;
import com.naisa.domain.floorplan.repository.FloorPlanImageRepository.CleanupCandidate;
import com.naisa.domain.workspace.service.FloorPlanReferenceService;
import com.naisa.global.storage.FileStorage;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 어디에서도 쓰지 않는 평면도 이미지를 지운다. 지금 페이지와 남아 있는 버전 기록이 가리키지 않고, 올린 지 하루가
 * 지난 이미지가 대상이다. 화면은 이미지를 올린 뒤 페이지에 등록하므로 막 올린 이미지는 아직 가리키는 곳이 없다.
 *
 * <p>DB 행을 먼저 지우고 파일을 지운다. 파일을 지우지 못하면 파일만 남고(다음에 다시 지우지 않는다), 화면이
 * 받을 수 없는 행은 남지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FloorPlanCleanupService {
	/** 올린 뒤 페이지에 등록하기까지 기다리는 시간 */
	static final Duration GRACE = Duration.ofHours(24);

	private final FloorPlanImageRepository imageRepository;
	private final FloorPlanReferenceService referenceService;
	private final FileStorage storage;
	private final TransactionTemplate transaction;

	@Scheduled(cron = "0 30 4 * * *")
	public void cleanUpDaily() {
		int deleted = cleanUp(LocalDateTime.now(ZoneOffset.UTC));
		if (deleted > 0) {
			log.info("쓰지 않는 평면도 이미지 {}개를 지웠습니다.", deleted);
		}
	}

	/** @return 지운 이미지 수 */
	public int cleanUp(LocalDateTime now) {
		Map<Long, List<CleanupCandidate>> byProject = imageRepository.findCreatedBefore(now.minus(GRACE)).stream()
			.collect(Collectors.groupingBy(CleanupCandidate::projectId));
		int deleted = 0;
		for (Map.Entry<Long, List<CleanupCandidate>> entry : byProject.entrySet()) {
			Set<String> referenced = referenceService.findReferencedImageIds(entry.getKey());
			for (CleanupCandidate image : entry.getValue()) {
				if (!referenced.contains(image.imageId()) && delete(image)) {
					deleted++;
				}
			}
		}
		return deleted;
	}

	private boolean delete(CleanupCandidate image) {
		if (!image.storageType().equals(storage.type())) {
			log.warn("다른 저장소의 평면도 이미지는 지우지 않습니다. projectId={}, imageId={}, storage={}",
				image.projectId(), image.imageId(), image.storageType());
			return false;
		}
		Boolean removed = transaction.execute(status -> {
			if (imageRepository.deleteImage(image.projectId(), image.imageId()) == 0) {
				// 그사이 다른 정리 작업이 지웠다.
				return false;
			}
			imageRepository.deleteFile(image.fileAssetId());
			return true;
		});
		if (!Boolean.TRUE.equals(removed)) {
			return false;
		}
		try {
			storage.delete(image.objectKey());
		} catch (RuntimeException exception) {
			log.warn("평면도 이미지 파일을 지우지 못했습니다. key={}", image.objectKey(), exception);
		}
		return true;
	}
}
