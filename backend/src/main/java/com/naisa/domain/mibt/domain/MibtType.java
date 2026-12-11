package com.naisa.domain.mibt.domain;

import java.util.List;

public record MibtType(String id, String name, String style, List<String> colors,
	List<String> keywords, String image) {

	public String description() {
		return switch (id) {
			case "M01" -> "정돈된 동선과 비워 둔 공간에서 편안함을 느끼는 유형";
			case "M02" -> "밝은 원목과 부드러운 패브릭으로 포근한 휴식을 만드는 유형";
			case "M03" -> "낮은 가구와 절제된 자연 소재로 차분함을 만드는 유형";
			case "M04" -> "식물과 유기적인 곡선으로 자연을 실내에 들이는 유형";
			case "M05" -> "밝고 개방적인 색과 가벼운 천연 소재를 선호하는 유형";
			case "M06" -> "세월의 흔적과 손맛이 느껴지는 전원풍 공간을 좋아하는 유형";
			case "M07" -> "정교한 비례와 금속·유리의 세련된 인상을 선호하는 유형";
			case "M08" -> "거친 재료와 묵직한 대비로 개성 있는 아지트를 만드는 유형";
			case "M09" -> "고급 소재와 깊은 색, 정돈된 장식을 선호하는 유형";
			case "M10" -> "시대감 있는 가구와 따뜻한 목재색을 모으는 유형";
			case "M11" -> "여행의 기억과 다양한 패턴을 자유롭게 겹치는 유형";
			case "M12" -> "선명한 색과 조형적인 오브제로 공간을 표현하는 유형";
			default -> throw new IllegalStateException("알 수 없는 MIBT 유형: " + id);
		};
	}
}
