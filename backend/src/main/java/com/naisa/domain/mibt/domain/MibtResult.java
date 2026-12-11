package com.naisa.domain.mibt.domain;

import java.time.LocalDateTime;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MibtResult {
	private Long id;
	private Long userId;
	private MibtMode mode;
	private String resultType;
	private String tiedTypes;
	private String questionVersion;
	private String scoringVersion;
	private LocalDateTime completedAt;

	public MibtResult(Long userId, MibtMode mode, String resultType, String tiedTypes,
		String questionVersion, String scoringVersion, LocalDateTime completedAt) {
		this.userId = userId;
		this.mode = mode;
		this.resultType = resultType;
		this.tiedTypes = tiedTypes;
		this.questionVersion = questionVersion;
		this.scoringVersion = scoringVersion;
		this.completedAt = completedAt;
	}
}
