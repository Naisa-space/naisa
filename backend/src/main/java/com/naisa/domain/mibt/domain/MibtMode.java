package com.naisa.domain.mibt.domain;

public enum MibtMode {
	QUICK("quick-v1"),
	DETAILED("detailed-v2");

	private final String activeQuestionVersion;

	MibtMode(String activeQuestionVersion) {
		this.activeQuestionVersion = activeQuestionVersion;
	}

	public String getActiveQuestionVersion() {
		return activeQuestionVersion;
	}

	public int getTestVersion() {
		return this == DETAILED ? 2 : 1;
	}
}
