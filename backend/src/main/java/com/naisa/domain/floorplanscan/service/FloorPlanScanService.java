package com.naisa.domain.floorplanscan.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.RejectedExecutionException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.naisa.domain.chat.integration.AiProperties;
import com.naisa.domain.floorplanscan.domain.FloorPlanPicture;
import com.naisa.domain.floorplanscan.domain.FloorPlanScan;
import com.naisa.domain.floorplanscan.integration.FloorPlanScanPrompt;
import com.naisa.domain.floorplanscan.integration.FloorPlanScanProperties;
import com.naisa.domain.floorplanscan.repository.FloorPlanScanRepository;
import com.naisa.domain.floorplanscan.repository.FloorPlanScanRepository.NewScan;
import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;
import com.naisa.global.image.ScanImage;

/**
 * 평면도 인식 요청과 조회. 흐름은 사진 가구 분석과 같다(202 → 화면이 작업 ID로 다시 묻는다).
 *
 * <ol>
 *   <li>권한: 편집할 수 있는 참여자만 요청한다. 결과는 참여자 누구나 본다.</li>
 *   <li>이미지: 다시 인코딩해 EXIF를 빼고 긴 변 1024px로 줄인다. 원본은 저장하지 않는다.</li>
 *   <li>재사용: 같은 이미지·지시문 버전의 완료 결과가 있으면 AI를 부르지 않는다.
 *   "다시 인식"(fresh)이나 요청 문구(hint)가 있으면 재사용하지 않는다. 사용자가 결과가 마음에 들지 않는다는 뜻이기 때문이다.</li>
 *   <li>한도: 사용자별 최근 24시간 호출 수. 검사와 예약은 사용자 행을 잠근 한 트랜잭션에서 한다.</li>
 *   <li>실행: 전용 실행기에 넘긴다. 대기열이 차면 바로 거절한다.</li>
 * </ol>
 */
@Service
public class FloorPlanScanService {

	private final ProjectService projectService;
	private final FloorPlanScanRepository repository;
	private final FloorPlanScanWorker worker;
	private final TaskExecutor executor;
	private final FloorPlanScanProperties properties;
	private final AiProperties ai;
	private final ObjectMapper objectMapper;
	private final TransactionTemplate transaction;
	private final Clock clock;

	@Autowired
	public FloorPlanScanService(ProjectService projectService, FloorPlanScanRepository repository,
		FloorPlanScanWorker worker, @Qualifier(FloorPlanScanExecutorConfig.EXECUTOR) TaskExecutor executor,
		FloorPlanScanProperties properties, AiProperties ai, ObjectMapper objectMapper,
		PlatformTransactionManager transactionManager) {
		this(projectService, repository, worker, executor, properties, ai, objectMapper, transactionManager,
			Clock.systemUTC());
	}

	FloorPlanScanService(ProjectService projectService, FloorPlanScanRepository repository,
		FloorPlanScanWorker worker, TaskExecutor executor, FloorPlanScanProperties properties, AiProperties ai,
		ObjectMapper objectMapper, PlatformTransactionManager transactionManager, Clock clock) {
		this.projectService = projectService;
		this.repository = repository;
		this.worker = worker;
		this.executor = executor;
		this.properties = properties;
		this.ai = ai;
		this.objectMapper = objectMapper;
		this.transaction = new TransactionTemplate(transactionManager);
		this.clock = clock;
	}

	/**
	 * @param fresh 이전 결과를 재사용하지 않고 다시 인식한다.
	 * @param hint  다시 인식할 때 덧붙이는 짧은 요청. null이나 빈 문자열이면 없다.
	 */
	public ScanView request(Long projectId, Long userId, byte[] content, boolean fresh, String hint) {
		if (projectService.getProject(projectId, userId).role() == ProjectRole.VIEWER) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "보기 권한으로는 평면도를 등록할 수 없습니다.");
		}
		String note = hint(hint);
		ScanImage image = FloorPlanPicture.normalize(content);
		LocalDateTime now = now();

		if (!fresh && note.isEmpty()) {
			String cached = repository.findCachedLayout(image.sha256(), FloorPlanScanPrompt.VERSION).orElse(null);
			if (cached != null) {
				NewScan scan = new NewScan(projectId, userId, image.sha256(), FloorPlanScanPrompt.VERSION,
					FloorPlanScan.DONE, cached, true, now);
				repository.insert(scan);
				return find(projectId, userId, scan.id);
			}
		}

		if (!ai.enabled()) throw new BusinessException(ErrorCode.AI_NOT_READY);
		NewScan scan = new NewScan(projectId, userId, image.sha256(), FloorPlanScanPrompt.VERSION,
			FloorPlanScan.PENDING, null, false, now);
		transaction.executeWithoutResult(status -> {
			repository.lockUser(userId);
			if (repository.countCallsSince(userId, now.minus(Duration.ofHours(24))) >= properties.getDailyLimit()) {
				throw new BusinessException(ErrorCode.FLOOR_PLAN_SCAN_DAILY_LIMIT);
			}
			repository.insert(scan);
		});
		try {
			executor.execute(() -> worker.run(scan.id, image.jpeg(), note));
		} catch (RejectedExecutionException exception) {
			repository.fail(scan.id, "요청이 많아 처리하지 못했어요.", now());
			throw new BusinessException(ErrorCode.FLOOR_PLAN_SCAN_BUSY);
		}
		return find(projectId, userId, scan.id);
	}

	public ScanView find(Long projectId, Long userId, Long scanId) {
		projectService.getProject(projectId, userId);
		FloorPlanScan scan = repository.find(scanId, projectId)
			.orElseThrow(() -> new BusinessException(ErrorCode.FLOOR_PLAN_SCAN_NOT_FOUND));
		JsonNode layout = scan.layout() == null ? null : objectMapper.readTree(scan.layout());
		return new ScanView(scan.id(), scan.status(), layout, scan.errorMessage(), scan.cached());
	}

	/** 제어 문자를 빼고 길이를 잰다. 긴 요청은 자르지 않고 거절해 사용자가 무엇이 빠졌는지 알게 한다. */
	private String hint(String raw) {
		if (raw == null) return "";
		String cleaned = raw.replaceAll("\\p{Cntrl}", " ").trim().replaceAll("\\s+", " ");
		if (cleaned.codePointCount(0, cleaned.length()) > properties.getMaxHintLength()) {
			throw new BusinessException(ErrorCode.FLOOR_PLAN_SCAN_HINT_TOO_LONG);
		}
		return cleaned;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}

	/** 화면에 돌려주는 작업 상태. 토큰·지연은 운영 기록이라 넣지 않는다. */
	public record ScanView(Long id, String status, JsonNode layout, String error, boolean cached) {
	}
}
