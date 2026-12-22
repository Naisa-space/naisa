package com.naisa.domain.workspace.domain;

import java.util.Set;

/** 배치에 저장할 수 있는 가구 종류. 저장 형식(PageContent)과 AI 배치 추천(ProposeLayoutTool)이 같이 쓴다. */
public final class FurnitureKinds {
	public static final Set<String> ALL = Set.of("sofa", "bed", "table", "desk", "chair", "wardrobe", "shelf",
		"tv", "fridge", "lamp", "plant", "rug", "box", "armchair", "dining", "nightstand", "drawer", "vanity",
		"mirror", "hanger", "curtain", "aircon", "washer", "shoerack");

	private FurnitureKinds() {}
}
