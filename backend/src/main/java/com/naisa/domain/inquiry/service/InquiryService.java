package com.naisa.domain.inquiry.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.naisa.domain.admin.service.AdminPage;
import com.naisa.domain.inquiry.domain.Inquiry;
import com.naisa.domain.inquiry.domain.InquiryCategory;
import com.naisa.domain.inquiry.domain.InquiryStatus;
import com.naisa.domain.inquiry.repository.InquiryRepository;
import com.naisa.domain.inquiry.repository.InquiryRepository.NewInquiry;
import com.naisa.domain.inquiry.repository.InquiryPhotoRepository;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.domain.workspace.service.WorkspaceDocumentService;
import com.naisa.domain.floorplan.service.FloorPlanImageService;
import com.naisa.domain.user.domain.UserRole;
import com.naisa.domain.user.service.UserService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;
import com.naisa.global.image.ScanImage;
import com.naisa.global.storage.FileStorage;
import tools.jackson.databind.JsonNode;

/**
 * 문의·피드백 접수와 관리자 처리.
 * 로그인하지 않아도 보낼 수 있으므로, 같은 사람(회원이면 회원 번호, 아니면 IP)은 1시간에 {@link #HOURLY_LIMIT}건까지만 받는다.
 * 회원 번호와 IP는 원래 값 대신 SHA-256만 저장한다.
 */
@Service
public class InquiryService {

	public static final int HOURLY_LIMIT = 5;

	private final InquiryRepository repository;
	private final UserService userService;
	private final Clock clock;
	private final ProjectService projectService;
	private final WorkspaceDocumentService workspaceService;
	private final InquiryPhotoRepository photos;
	private final FileStorage storage;
	private final FloorPlanImageService floorPlans;

	@Autowired
	public InquiryService(InquiryRepository repository, UserService userService, ProjectService projectService,
		WorkspaceDocumentService workspaceService, InquiryPhotoRepository photos, FileStorage storage,
		FloorPlanImageService floorPlans) {
		this.repository = repository;
		this.userService = userService;
		this.clock = Clock.systemUTC();
		this.projectService = projectService;
		this.workspaceService = workspaceService;
		this.photos = photos;
		this.storage = storage;
		this.floorPlans = floorPlans;
	}

	@Transactional
	public InquiryReceipt submit(Long userId, String clientIp, InquiryCategory category, String title, String content,
		String email, Long workspaceId, List<byte[]> attachments) {
		if (workspaceId != null || !attachments.isEmpty()) {
			if (userId == null) throw new BusinessException(ErrorCode.UNAUTHORIZED);
			if (!userService.findAccess(userId).map(access -> access.signupCompleted()).orElse(false)) {
				throw new BusinessException(ErrorCode.FORBIDDEN);
			}
		}
		if (workspaceId != null) projectService.getProject(workspaceId, userId);
		if (attachments.size() > 3) throw new BusinessException(ErrorCode.INQUIRY_PHOTO_INVALID);
		String clientHash = sha256(userId != null ? "user:" + userId : "ip:" + clientIp);
		LocalDateTime now = now();
		if (repository.countSince(clientHash, now.minusHours(1)) >= HOURLY_LIMIT) {
			throw new BusinessException(ErrorCode.INQUIRY_RATE_LIMIT);
		}
		List<ScanImage> images = attachments.stream().map(bytes -> ScanImage.normalize(bytes, 2048,
			new ScanImage.Errors(ErrorCode.INQUIRY_PHOTO_INVALID, ErrorCode.INQUIRY_PHOTO_TOO_LARGE))).toList();
		NewInquiry row = new NewInquiry();
		row.userId = userId;
		row.workspaceId = workspaceId;
		row.category = category;
		row.title = title.strip();
		row.content = content.strip();
		row.email = email == null || email.isBlank() ? null : email.strip();
		row.clientHash = clientHash;
		row.now = now;
		if (row.title.isEmpty() || row.content.isEmpty()) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "제목과 내용을 입력해 주세요.");
		}
		repository.insert(row);
		for (ScanImage image : images) {
			String key = "inquiries/" + row.id + "/" + UUID.randomUUID() + ".jpg";
			// Register before writing so a partial write or DB commit failure is cleaned up too.
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCompletion(int status) {
					if (status != STATUS_COMMITTED) storage.delete(key);
				}
			});
			storage.write(key, image.jpeg());
			photos.insert(row.id, key);
		}
		return new InquiryReceipt(row.id, now);
	}

	@Transactional(readOnly = true)
	public List<InquiryPhotoRepository.Photo> photos(Long userId, Long inquiryId) {
		requirePhotoAccess(userId, inquiryId);
		return photos.list(inquiryId);
	}

	@Transactional(readOnly = true)
	public byte[] photo(Long userId, Long inquiryId, Long photoId) {
		requirePhotoAccess(userId, inquiryId);
		return photos.findKey(inquiryId, photoId).flatMap(storage::read)
			.orElseThrow(() -> new BusinessException(ErrorCode.INQUIRY_NOT_FOUND));
	}

	private void requirePhotoAccess(Long userId, Long inquiryId) {
		Inquiry inquiry = find(inquiryId);
		if (!userId.equals(inquiry.userId())
			&& !userService.findAccess(userId).map(access -> access.has(UserRole.ADMIN)).orElse(false)) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
	}

	@Transactional(readOnly = true)
	public InquiryWorkspace workspace(Long adminId, Long inquiryId) {
		Inquiry inquiry = get(adminId, inquiryId);
		if (inquiry.workspaceId() == null) throw new BusinessException(ErrorCode.INQUIRY_NOT_FOUND);
		return new InquiryWorkspace(inquiry.workspaceId(), workspaceService.readForInquiry(inquiry.workspaceId()));
	}

	public record InquiryWorkspace(Long workspaceId, JsonNode pages) {
	}

	@Transactional(readOnly = true)
	public FloorPlanImageService.PlanImageContent floorPlan(Long adminId, Long inquiryId, String imageId) {
		InquiryWorkspace workspace = workspace(adminId, inquiryId);
		for (JsonNode page : workspace.pages()) {
			if (imageId.equals(page.path("floorPlan").path("imageId").asString(""))) {
				return floorPlans.readForInquiry(workspace.workspaceId(), imageId);
			}
		}
		throw new BusinessException(ErrorCode.INQUIRY_NOT_FOUND);
	}

	@Transactional(readOnly = true)
	public AdminPage<Inquiry> list(Long adminId, InquiryStatus status, int page, int size) {
		userService.requireRole(adminId, UserRole.ADMIN);
		return AdminPage.of(repository.findAll(status, size, (long) page * size), page, size, repository.count(status));
	}

	@Transactional(readOnly = true)
	public Inquiry get(Long adminId, Long inquiryId) {
		userService.requireRole(adminId, UserRole.ADMIN);
		return find(inquiryId);
	}

	/** 처리 완료나 다시 접수로 바꾸고 관리자 메모를 남긴다. */
	@Transactional
	public Inquiry changeStatus(Long adminId, Long inquiryId, InquiryStatus status, String memo) {
		userService.requireRole(adminId, UserRole.ADMIN);
		find(inquiryId);
		String cleanMemo = memo == null || memo.isBlank() ? null : memo.strip();
		boolean resolved = status == InquiryStatus.RESOLVED;
		repository.updateStatus(inquiryId, status, cleanMemo, resolved ? adminId : null, resolved ? now() : null);
		return find(inquiryId);
	}

	private Inquiry find(Long inquiryId) {
		return repository.findById(inquiryId).orElseThrow(() -> new BusinessException(ErrorCode.INQUIRY_NOT_FOUND));
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock.withZone(ZoneOffset.UTC)).truncatedTo(ChronoUnit.MILLIS);
	}

	private static String sha256(String value) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException(exception);
		}
	}
}
