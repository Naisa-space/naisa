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
	private String nearbyTypes;
	private String questionVersion;
	private String scoringVersion;
	private LocalDateTime completedAt;
	private int testVersion;
	private String typeVersion;
	private String scoresJson;

	public MibtResult(Long userId, MibtMode mode, String resultType, String tiedTypes, String nearbyTypes,
		String questionVersion, String scoringVersion, LocalDateTime completedAt) {
		this.userId = userId;
		this.mode = mode;
		this.resultType = resultType;
		this.tiedTypes = tiedTypes;
		this.nearbyTypes = nearbyTypes;
		this.questionVersion = questionVersion;
		this.scoringVersion = scoringVersion;
		this.completedAt = completedAt;
	}

	public void captureScores(int testVersion, String typeVersion, String scoresJson) {
		this.testVersion = testVersion;
		this.typeVersion = typeVersion;
		this.scoresJson = scoresJson;
	}
}
