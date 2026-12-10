package com.naisa.domain.project.domain;

import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProjectMember {

	private Long projectId;
	private Long userId;
	private ProjectRole role;
	private LocalDateTime joinedAt;
}
