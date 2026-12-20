package com.naisa.domain.furniturescan.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.RejectedExecutionException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.chat.integration.AiProperties;
import com.naisa.domain.furniturescan.domain.FurnitureScan;
import com.naisa.domain.furniturescan.domain.ScanImage;
import com.naisa.domain.furniturescan.integration.FurnitureScanPrompt;
import com.naisa.domain.furniturescan.integration.FurnitureScanProperties;
import com.naisa.domain.furniturescan.repository.FurnitureScanRepository;
import com.naisa.domain.furniturescan.repository.FurnitureScanRepository.NewScan;
import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

/**
 * 가구 사진 분석 요청과 조회. 요청은 작업을 만들고 바로 돌아간다(202). 화면은 작업 ID로 결과를 물어본다.
 *
 * <ol>
 *   <li>권한: 편집할 수 있는 참여자만 요청한다. 결과는 참여자 누구나 본다.</li>
 *   <li>사진: 다시 인코딩해 EXIF를 빼고 크기를 줄인다. 원본은 어디에도 저장하지 않는다.</li>
 *   <li>재사용: 다시 인코딩한 사진의 해시와 지시문 버전이 같은 완료 결과가 있으면 AI를 부르지 않는다.</li>
 *   <li>한도: 사용자별 24시간 호출 수. 재사용한 결과는 세지 않는다.</li>
 *   <li>실행: 전용 실행기에 넘긴다. 대기열이 차면 기다리게 하지 않고 바로 거절한다.</li>
 * </ol>
 */
@Service
public class FurnitureScanService {

	private final ProjectService projectService;
	private final FurnitureScanRepository repository;
	private final FurnitureScanWorker worker;
	private final TaskExecutor executor;
	private final FurnitureScanProperties properties;
	private final AiProperties ai;
	private final ObjectMapper objectMapper;
	private final Clock clock;

	@Autowired
	public FurnitureScanService(ProjectService projectService, FurnitureScanRepository repository,
		FurnitureScanWorker worker, @Qualifier(FurnitureScanExecutorConfig.EXECUTOR) TaskExecutor executor,
		FurnitureScanProperties properties, AiProperties ai, ObjectMapper objectMapper) {
		this(projectService, repository, worker, executor, properties, ai, objectMapper, Clock.systemUTC());
	}

	FurnitureScanService(ProjectService projectService, FurnitureScanRepository repository,
		FurnitureScanWorker worker, TaskExecutor executor, FurnitureScanProperties properties, AiProperties ai,
		ObjectMapper objectMapper, Clock clock) {
		this.projectService = projectService;
		this.repository = repository;
		this.worker = worker;
		this.executor = executor;
		this.properties = properties;
		this.ai = ai;
		this.objectMapper = objectMapper;
		this.clock = clock;
	}

	public ScanView request(Long projectId, Long userId, byte[] content) {
		if (projectService.getProject(projectId, userId).role() == ProjectRole.VIEWER) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "보기 권한으로는 가구를 추가할 수 없습니다.");
		}
		ScanImage image = ScanImage.normalize(content);
		LocalDateTime now = now();

		String cached = repository.findCachedSpec(image.sha256(), FurnitureScanPrompt.VERSION).orElse(null);
		if (cached != null) {
			NewScan scan = new NewScan(projectId, userId, image.sha256(), FurnitureScanPrompt.VERSION,
				FurnitureScan.DONE, cached, true, now);
			repository.insert(scan);
			return find(projectId, userId, scan.id);
		}

		if (!ai.enabled()) throw new BusinessException(ErrorCode.AI_NOT_READY);
		LocalDateTime since = now.minus(Duration.ofHours(24));
		if (repository.countCallsSince(userId, since) >= properties.getDailyLimit()) {
			throw new BusinessException(ErrorCode.FURNITURE_SCAN_DAILY_LIMIT);
		}
		NewScan scan = new NewScan(projectId, userId, image.sha256(), FurnitureScanPrompt.VERSION,
			FurnitureScan.PENDING, null, false, now);
		repository.insert(scan);
		try {
			executor.execute(() -> worker.run(scan.id, image.jpeg()));
		} catch (RejectedExecutionException exception) {
			repository.fail(scan.id, "요청이 많아 처리하지 못했어요.", now());
			throw new BusinessException(ErrorCode.FURNITURE_SCAN_BUSY);
		}
		return find(projectId, userId, scan.id);
	}

	public ScanView find(Long projectId, Long userId, Long scanId) {
		projectService.getProject(projectId, userId);
		FurnitureScan scan = repository.find(scanId, projectId)
			.orElseThrow(() -> new BusinessException(ErrorCode.FURNITURE_SCAN_NOT_FOUND));
		JsonNode spec = scan.spec() == null ? null : objectMapper.readTree(scan.spec());
		return new ScanView(scan.id(), scan.status(), spec, scan.errorMessage(), scan.cached());
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}

	/** 화면에 돌려주는 작업 상태. 토큰·지연은 운영 기록이라 넣지 않는다. */
	public record ScanView(Long id, String status, JsonNode spec, String error, boolean cached) {
	}
}
