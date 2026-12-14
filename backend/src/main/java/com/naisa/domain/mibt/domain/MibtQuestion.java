package com.naisa.domain.mibt.domain;

import java.util.List;
import java.util.Map;

public record MibtQuestion(String id, String question, DisplayMode mode, List<Option> options) {

	public enum DisplayMode { TEXT, IMAGE }

	public record Option(String id, String label, Map<String, Integer> weights, String image, String imageBrief) {
	}
}
