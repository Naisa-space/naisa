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
		this.name = requireName(name);
		this.moveDate = requireMoveDate(moveDate);
		this.createKey = createKey;
		this.headSeq = 0L;
		this.createdAt = LocalDateTime.now(ZoneOffset.UTC);
		this.updatedAt = createdAt;
	}

	public void update(String name, LocalDate moveDate) {
		this.name = requireName(name);
		this.moveDate = requireMoveDate(moveDate);
		this.updatedAt = LocalDateTime.now(ZoneOffset.UTC);
	}

	private static String requireName(String name) {
		if (name == null || name.isBlank()) {
			throw new IllegalArgumentException("프로젝트 이름은 비어 있을 수 없습니다.");
		}
		String normalized = name.trim();
		if (normalized.length() > 100) {
			throw new IllegalArgumentException("프로젝트 이름은 100자 이하여야 합니다.");
		}
		return normalized;
	}

	private static LocalDate requireMoveDate(LocalDate moveDate) {
		if (moveDate == null) {
			throw new IllegalArgumentException("이사 예정일을 입력해 주세요.");
		}
		return moveDate;
	}
}
