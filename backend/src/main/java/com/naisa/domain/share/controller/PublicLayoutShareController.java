package com.naisa.domain.share.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import tools.jackson.databind.JsonNode;

import com.naisa.domain.share.service.LayoutShareService;
import com.naisa.domain.share.service.LayoutShareService.PublicLayout;
import com.naisa.global.response.ApiResponse;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/public/layout-shares")
@RequiredArgsConstructor
@Validated
public class PublicLayoutShareController {

	private final LayoutShareService shareService;

	@GetMapping("/{token}")
	public ResponseEntity<ApiResponse<PublicLayoutResponse>> get(
		@PathVariable String token) {
		PublicLayout layout = shareService.getPublicLayout(token);
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.header(HttpHeaders.PRAGMA, "no-cache")
			.header("Referrer-Policy", "no-referrer")
			.body(ApiResponse.ok(PublicLayoutResponse.from(layout)));
	}

	public record PublicLayoutResponse(PublicVersion version, LocalDateTime expiresAt,
		CoordinateSystem coordinateSystem, List<PublicPage> pages, List<PageGuide> guides) {

		static PublicLayoutResponse from(PublicLayout layout) {
			List<PublicPage> pages = new ArrayList<>();
			for (JsonNode page : layout.pages()) {
				pages.add(PublicPage.from(page));
			}
			return new PublicLayoutResponse(
				new PublicVersion(layout.version().id(), layout.version().versionNo(), layout.version().createdAt()),
				layout.expiresAt(), new CoordinateSystem("TOP_LEFT", "RIGHT", "DOWN", "MM", "CLOCKWISE"), pages,
				pages.stream().map(PageGuide::from).toList());
		}
	}

	public record PublicVersion(Long id, Integer versionNo, LocalDateTime createdAt) {
	}

	public record CoordinateSystem(String origin, String positiveX, String positiveZ, String unit,
		String rotation) {
	}

	public record PublicPage(String id, String name, String wallpaper, PublicFloorPlan floorPlan,
		List<PublicRoom> rooms, List<PublicFurniture> furniture) {

		static PublicPage from(JsonNode page) {
			List<PublicRoom> rooms = new ArrayList<>();
			page.get("rooms").forEach(room -> rooms.add(PublicRoom.from(room)));
			List<PublicFurniture> furniture = new ArrayList<>();
			page.get("furniture").forEach(item -> furniture.add(PublicFurniture.from(item)));
			JsonNode plan = page.get("floorPlan");
			return new PublicPage(text(page, "id"), text(page, "name"), text(page, "wallpaper"),
				plan == null || plan.isNull()
					? null : new PublicFloorPlan(decimal(plan, "width"), decimal(plan, "depth")),
				rooms, furniture);
		}
	}

	public record PublicFloorPlan(double width, double depth) {
	}

	/** openTo는 벽 없이 이어진 옆방 ID다. 없으면 빈 목록이다. */
	public record PublicRoom(String id, String name, double width, double depth, double height,
		double x, double z, List<PublicOpening> openings, List<String> openTo) {

		static PublicRoom from(JsonNode room) {
			List<PublicOpening> openings = new ArrayList<>();
			room.get("openings").forEach(opening -> openings.add(PublicOpening.from(opening)));
			List<String> openTo = new ArrayList<>();
			JsonNode linked = room.get("openTo");
			if (linked != null && linked.isArray()) linked.forEach(id -> openTo.add(id.stringValue()));
			return new PublicRoom(text(room, "id"), text(room, "name"), decimal(room, "width"),
				decimal(room, "depth"), decimal(room, "height"), decimal(room, "x"), decimal(room, "z"), openings,
				openTo);
		}
	}

	/** doorType은 문 종류다. 여닫이로 정해 두었거나 창이면 null이다. */
	public record PublicOpening(String type, String wall, double offset, double width, String hinge,
		String swing, String doorType) {

		static PublicOpening from(JsonNode opening) {
			return new PublicOpening(text(opening, "type"), text(opening, "wall"),
				decimal(opening, "offset"), decimal(opening, "width"),
				opening.hasNonNull("hinge") ? text(opening, "hinge") : null,
				opening.hasNonNull("swing") ? text(opening, "swing") : null,
				opening.hasNonNull("doorType") ? text(opening, "doorType") : null);
		}
	}

	public record PublicFurniture(String id, int number, String kind, String name, String status,
		double width, double depth, double height, double x, double z, int rotation, String tone) {

		static PublicFurniture from(JsonNode item) {
			return new PublicFurniture(text(item, "id"), item.get("number").intValue(), text(item, "kind"),
				text(item, "name"), text(item, "status"), decimal(item, "width"), decimal(item, "depth"),
				decimal(item, "height"), decimal(item, "x"), decimal(item, "z"), item.get("rotation").intValue(),
				item.hasNonNull("tone") ? text(item, "tone") : null);
		}
	}

	public record PageGuide(String pageId, String pageName, List<RoomGuide> rooms) {

		static PageGuide from(PublicPage page) {
			List<RoomGuide> guides = page.rooms().stream()
				.map(room -> RoomGuide.from(room, page.furniture().stream().filter(item -> contains(room, item)).toList()))
				.collect(java.util.stream.Collectors.toCollection(ArrayList::new));
			List<PublicFurniture> unassigned = page.furniture().stream()
				.filter(item -> page.rooms().stream().noneMatch(room -> contains(room, item)))
				.toList();
			if (!unassigned.isEmpty()) {
				guides.add(RoomGuide.from(null, unassigned));
			}
			return new PageGuide(page.id(), page.name(), guides);
		}
	}

	public record RoomGuide(String roomId, String roomName, List<FurnitureGuide> furniture) {

		static RoomGuide from(PublicRoom room, List<PublicFurniture> items) {
			return new RoomGuide(room == null ? null : room.id(), room == null ? "방 미지정" : room.name(),
				items.stream().map(item -> FurnitureGuide.from(room, item)).toList());
		}
	}

	public record FurnitureGuide(String id, int number, String name, double x, double z,
		Double offsetFromLeft, Double offsetFromTop, int rotationDegrees, String facing) {

		static FurnitureGuide from(PublicRoom room, PublicFurniture item) {
			return new FurnitureGuide(item.id(), item.number(), item.name(), item.x(), item.z(),
				room == null ? null : item.x() - room.x(), room == null ? null : item.z() - room.z(),
				item.rotation(), facingLabel(item.rotation()));
		}
	}

	private static boolean contains(PublicRoom room, PublicFurniture item) {
		return item.x() >= room.x() && item.x() <= room.x() + room.width()
			&& item.z() >= room.z() && item.z() <= room.z() + room.depth();
	}

	private static String facingLabel(int rotation) {
		return switch (rotation) {
			case 0 -> "아래쪽(+Z)";
			case 90 -> "왼쪽(-X)";
			case 180 -> "위쪽(-Z)";
			case 270 -> "오른쪽(+X)";
			default -> "없음";
		};
	}

	private static String text(JsonNode node, String field) {
		return node.get(field).stringValue();
	}

	private static double decimal(JsonNode node, String field) {
		return node.get(field).doubleValue();
	}
}
