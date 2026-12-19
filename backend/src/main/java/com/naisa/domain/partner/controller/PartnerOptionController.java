package com.naisa.domain.partner.controller;

import java.util.Arrays;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.partner.domain.MovingServiceType;
import com.naisa.domain.partner.domain.ServiceRegion;
import com.naisa.global.response.ApiResponse;

/** 업체 설정 화면이 그리는 선택 항목. 값의 기준은 서버 enum이다. 로그인한 회원 누구나 읽는다. */
@RestController
public class PartnerOptionController {

	@GetMapping("/api/partner-options")
	public ApiResponse<PartnerOptions> options() {
		return ApiResponse.ok(new PartnerOptions(
			Arrays.stream(ServiceRegion.values()).map(region -> new Option(region.name(), region.label())).toList(),
			services(MovingServiceType.Category.MOVE_TYPE), services(MovingServiceType.Category.SERVICE_OPTION)));
	}

	private static List<Option> services(MovingServiceType.Category category) {
		return Arrays.stream(MovingServiceType.values()).filter(type -> type.category() == category)
			.map(type -> new Option(type.name(), type.label())).toList();
	}

	public record Option(String code, String label) {
	}

	public record PartnerOptions(List<Option> regions, List<Option> moveTypes, List<Option> serviceOptions) {
	}
}
