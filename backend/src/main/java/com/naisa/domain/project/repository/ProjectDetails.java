package com.naisa.domain.project.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.naisa.domain.project.domain.ProjectRole;

public record ProjectDetails(
	Long id,
	Long ownerId,
	String ownerDisplayName,
	String name,
	LocalDate moveDate,
	String address,
	ProjectRole role,
	long participantCount,
	LocalDateTime createdAt,
	LocalDateTime updatedAt) {

	public Long workspaceId() {
		return id;
	}
}
