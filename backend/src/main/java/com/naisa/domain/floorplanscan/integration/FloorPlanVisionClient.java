package com.naisa.domain.floorplanscan.integration;

import tools.jackson.databind.JsonNode;

/** 평면도 한 장을 AI에 보내 구조 JSON을 받는다. 시험에서는 가짜로 바꾼다. */
public interface FloorPlanVisionClient {

	/**
	 * @param jpeg 긴 변 1024px로 다시 만든 JPEG
	 * @param hint 다시 인식할 때 사용자가 덧붙인 짧은 요청. 없으면 빈 문자열
	 * @throws TransientVisionException 시간 초과·공급자 5xx·429처럼 다시 시도할 만한 오류
	 */
	Result describe(byte[] jpeg, String hint);

	/** @param output 모델이 낸 JSON. 형식 검사 전이다. JSON이 아닌 답이면 null이고, 사용량은 그대로 담는다. */
	record Result(JsonNode output, int inputTokens, int outputTokens) {
	}

	class TransientVisionException extends RuntimeException {
		public TransientVisionException(String message) {
			super(message);
		}
	}
}
