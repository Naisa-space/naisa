package com.naisa.domain.project.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MoveProject {

	private Long id;
	private Long ownerId;
	private String name;
	private LocalDate moveDate;
	private String createKey;
	private long headSeq;
	private LocalDateTime createdAt;
	private LocalDateTime deletedAt;
	private LocalDateTime updatedAt;

	public MoveProject(Long ownerId, String name, LocalDate moveDate, String createKey) {
		this.ownerId = ownerId;
		this.name = normalizeName(name);
		this.moveDate = validateMoveDate(moveDate);
		this.createKey = createKey;
		this.headSeq = 0L;
		this.createdAt = LocalDateTime.now(ZoneOffset.UTC);
		this.updatedAt = createdAt;
	}

	public void update(String name, LocalDate moveDate) {
		this.name = normalizeName(name);
		this.moveDate = validateMoveDate(moveDate);
		this.updatedAt = LocalDateTime.now(ZoneOffset.UTC);
	}

	public static String normalizeName(String name) {
		if (name == null || name.isBlank()) {
			throw new IllegalArgumentException("프로젝트 이름은 비어 있을 수 없습니다.");
		}
		String normalized = name.trim();
		if (normalized.length() > 100) {
			throw new IllegalArgumentException("프로젝트 이름은 100자 이하여야 합니다.");
		}
		return normalized;
	}

	public static LocalDate validateMoveDate(LocalDate moveDate) {
		if (moveDate == null) {
			throw new IllegalArgumentException("이사 예정일을 입력해 주세요.");
		}
		if (!isSupportedMoveDate(moveDate)) {
			throw new IllegalArgumentException("이사 예정일은 1000년부터 9999년 사이여야 합니다.");
		}
		return moveDate;
	}

	public static boolean isSupportedMoveDate(LocalDate moveDate) {
		return moveDate.getYear() >= 1000 && moveDate.getYear() <= 9999;
	}
}
