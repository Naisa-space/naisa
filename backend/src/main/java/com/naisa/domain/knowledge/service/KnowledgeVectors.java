package com.naisa.domain.knowledge.service;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Base64;

/** 벡터 저장 형식(float32 리틀 엔디언 + Base64)과 코사인 유사도. */
final class KnowledgeVectors {
	private KnowledgeVectors() { }

	static String encode(float[] vector) {
		ByteBuffer buffer = ByteBuffer.allocate(vector.length * Float.BYTES).order(ByteOrder.LITTLE_ENDIAN);
		for (float value : vector) buffer.putFloat(value);
		return Base64.getEncoder().encodeToString(buffer.array());
	}

	static float[] decode(String encoded) {
		ByteBuffer buffer = ByteBuffer.wrap(Base64.getDecoder().decode(encoded)).order(ByteOrder.LITTLE_ENDIAN);
		float[] vector = new float[buffer.remaining() / Float.BYTES];
		for (int i = 0; i < vector.length; i++) vector[i] = buffer.getFloat();
		return vector;
	}

	/** 길이가 다르거나 0벡터면 0. */
	static double cosine(float[] left, float[] right) {
		if (left.length != right.length || left.length == 0) return 0;
		double dot = 0, leftNorm = 0, rightNorm = 0;
		for (int i = 0; i < left.length; i++) {
			dot += left[i] * right[i];
			leftNorm += left[i] * left[i];
			rightNorm += right[i] * right[i];
		}
		if (leftNorm == 0 || rightNorm == 0) return 0;
		return dot / (Math.sqrt(leftNorm) * Math.sqrt(rightNorm));
	}
}
