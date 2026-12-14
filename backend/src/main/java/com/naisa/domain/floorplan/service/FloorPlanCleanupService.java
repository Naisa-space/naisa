package com.naisa.domain.floorplan.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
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
 * <p>프로젝트마다 편집과 같은 잠금을 잡고 가리키는 이미지를 다시 읽은 뒤 DB 행을 지운다. 정리 중에 들어온 편집은
 * 기다렸다가 반영되고, 먼저 저장된 편집이 가리킨 이미지는 지우지 않는다.
 *
 * <p>파일은 DB 삭제가 커밋된 뒤에 지운다. 파일을 지우지 못하면 파일만 남고(다음에 다시 지우지 않는다), 화면이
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
		LocalDateTime cutoff = now.minus(GRACE);
		Map<Long, List<CleanupCandidate>> byProject = imageRepository.findCreatedBefore(cutoff).stream()
			.collect(Collectors.groupingBy(CleanupCandidate::projectId));
		int deleted = 0;
		for (Map.Entry<Long, List<CleanupCandidate>> entry : byProject.entrySet()) {
			List<CleanupCandidate> removed = transaction.execute(
				status -> deleteRows(entry.getKey(), entry.getValue(), cutoff));
			for (CleanupCandidate image : removed) {
				deleteFile(image);
			}
			deleted += removed.size();
		}
		return deleted;
	}

	/** 잠금을 잡은 트랜잭션 안에서 부른다. 잠금은 트랜잭션이 끝날 때 풀린다. */
	private List<CleanupCandidate> deleteRows(Long projectId, List<CleanupCandidate> candidates, LocalDateTime cutoff) {
		Set<String> referenced = referenceService.lockAndFindReferencedImageIds(projectId);
		List<CleanupCandidate> removed = new ArrayList<>();
		for (CleanupCandidate image : candidates) {
			if (referenced.contains(image.imageId())) {
				continue;
			}
			if (!image.storageType().equals(storage.type())) {
				log.warn("다른 저장소의 평면도 이미지는 지우지 않습니다. projectId={}, imageId={}, storage={}",
					image.projectId(), image.imageId(), image.storageType());
				continue;
			}
			// 0이면 그사이 다른 정리 작업이 지웠거나, 다시 올렸거나, 지운 뒤 같은 ID로 새로 올렸다.
			if (imageRepository.deleteImage(image, cutoff) > 0) {
				imageRepository.deleteFile(image.fileAssetId());
				removed.add(image);
			}
		}
		return removed;
	}

	private void deleteFile(CleanupCandidate image) {
		try {
			storage.delete(image.objectKey());
		} catch (RuntimeException exception) {
			log.warn("평면도 이미지 파일을 지우지 못했습니다. key={}", image.objectKey(), exception);
		}
	}
}
