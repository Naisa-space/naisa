package com.naisa.domain.furniturescan.integration;

import tools.jackson.databind.JsonNode;

/** 가구 사진 한 장을 AI에 보내 사양 JSON을 받는다. 시험에서는 가짜로 바꾼다. */
public interface FurnitureVisionClient {

	/**
	 * @param jpeg 긴 변 512px로 다시 만든 JPEG
	 * @throws TransientVisionException 시간 초과·공급자 5xx·429처럼 다시 시도할 만한 오류
	 */
	Result describe(byte[] jpeg);

	/** @param output 모델이 낸 JSON. 형식 검사 전이다. JSON이 아닌 답이면 null이고, 사용량은 그대로 담는다. */
	record Result(JsonNode output, int inputTokens, int outputTokens) {
	}

	class TransientVisionException extends RuntimeException {
		public TransientVisionException(String message) {
			super(message);
		}
	}
}
