package com.naisa.domain.mibt.domain;

public enum MibtMode {
	QUICK("quick-v1"),
	DETAILED("detailed-v1");

	private final String activeQuestionVersion;

	MibtMode(String activeQuestionVersion) {
		this.activeQuestionVersion = activeQuestionVersion;
	}

	public String getActiveQuestionVersion() {
		return activeQuestionVersion;
	}
}
