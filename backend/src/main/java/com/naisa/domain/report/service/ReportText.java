package com.naisa.domain.report.service;

/** 신고 내용과 처리 사유. 서식 없는 글로만 다룬다. 길이는 요청 DTO가 먼저 확인한다. */
final class ReportText {

	private ReportText() {
	}

	/** 앞뒤 공백을 지우고, 남은 글이 없으면 null */
	static String clean(String value) {
		String text = value == null ? "" : value.strip().replace("\r\n", "\n");
		return text.isEmpty() ? null : text;
	}
}
