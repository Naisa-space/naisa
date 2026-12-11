package com.naisa.domain.floorplan.domain;

/** 저장된 평면도 이미지와 그 파일 정보 */
public record StoredPlanImage(String imageId, String storageType, String objectKey, String mimeType, Long sizeBytes,
	byte[] fileHash, Integer width, Integer height) {
}
