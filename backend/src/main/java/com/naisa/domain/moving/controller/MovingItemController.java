package com.naisa.domain.moving.controller;

import java.math.BigDecimal;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.naisa.domain.moving.domain.MovingItemKind;
import com.naisa.domain.moving.service.MovingInventory;
import com.naisa.domain.moving.service.MovingInventoryService;
import com.naisa.domain.moving.service.MovingInventoryService.ImportResult;
import com.naisa.global.response.ApiResponse;
import com.naisa.global.security.NaisaOAuth2User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 이삿짐 목록. 조회는 모든 참여자, 변경은 OWNER·EDITOR가 할 수 있고 변경 응답은 최신 목록과 집계다. */
@RestController
@RequestMapping("/api/projects/{projectId}/moving-items")
@RequiredArgsConstructor
@Validated
public class MovingItemController {

	private final MovingInventoryService inventoryService;

	@GetMapping
	public ApiResponse<MovingInventory> getInventory(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId) {
		return ApiResponse.ok(inventoryService.getInventory(projectId, principal.userId()));
	}

	@PostMapping("/imports")
	public ApiResponse<ImportResult> importOwnedFurniture(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId) {
		return ApiResponse.ok(inventoryService.importOwnedFurniture(projectId, principal.userId()));
	}

	@PostMapping
	public ApiResponse<MovingInventory> create(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @Valid @RequestBody ItemRequest request) {
		return ApiResponse.ok(inventoryService.createManual(projectId, principal.userId(), request.kind(),
			request.name(), request.roomId(), request.quantity(), request.widthMm(), request.depthMm(),
			request.heightMm()));
	}

	@PutMapping("/{itemId}")
	public ApiResponse<MovingInventory> update(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long itemId,
		@Valid @RequestBody ItemRequest request) {
		return ApiResponse.ok(inventoryService.update(projectId, itemId, principal.userId(), request.kind(),
			request.name(), request.roomId(), request.quantity(), request.widthMm(), request.depthMm(),
			request.heightMm()));
	}

	@PatchMapping("/{itemId}/inclusion")
	public ApiResponse<MovingInventory> setIncluded(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long itemId,
		@Valid @RequestBody InclusionRequest request) {
		return ApiResponse.ok(inventoryService.setIncluded(projectId, itemId, principal.userId(),
			request.included()));
	}

	@DeleteMapping("/{itemId}")
	public ApiResponse<MovingInventory> delete(@AuthenticationPrincipal NaisaOAuth2User principal,
		@PathVariable @Positive Long projectId, @PathVariable @Positive Long itemId) {
		return ApiResponse.ok(inventoryService.delete(projectId, itemId, principal.userId()));
	}

	/** 치수는 mm, 선택 입력이다. 세 치수가 모두 있어야 부피를 계산한다. */
	public record ItemRequest(
		@NotNull MovingItemKind kind,
		@NotBlank @Size(max = 100) String name,
		@Size(min = 1, max = 64) String roomId,
		@NotNull @Positive @Max(MovingInventoryService.MAX_QUANTITY) Integer quantity,
		@Positive @DecimalMax("1000000") @Digits(integer = 7, fraction = 3) BigDecimal widthMm,
		@Positive @DecimalMax("1000000") @Digits(integer = 7, fraction = 3) BigDecimal depthMm,
		@Positive @DecimalMax("1000000") @Digits(integer = 7, fraction = 3) BigDecimal heightMm) {
	}

	public record InclusionRequest(@NotNull Boolean included) {
	}
}
