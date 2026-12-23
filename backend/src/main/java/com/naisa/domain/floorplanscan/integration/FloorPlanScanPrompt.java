package com.naisa.domain.floorplanscan.integration;

/**
 * 평면도 인식 지시문. 바꾸면 {@link #VERSION}을 올린다. 같은 이미지라도 버전이 다르면 예전 결과를 재사용하지 않는다.
 *
 * <p>평면도는 그리는 방식이 제각각이다(분양 도면, 손그림, 치수 있음·없음, 가구·타일 그림, 단지 공용부·도로 표기).
 * 그래서 다음을 미리 정해 같은 도면이면 같은 답이 나오게 한다.
 * <ul>
 *   <li>무엇이 방인가: 한 세대 안의 실내만. 공용 계단·엘리베이터·실외기 자리·대지 경계·도로·치수선은 뺀다.</li>
 *   <li>모양: 모든 방은 축에 나란한 직사각형. L자·트인 공간은 직사각형 여러 개로 나눈다(화면의 방 모델이 직사각형이다).</li>
 *   <li>축척: 치수 글자 → 문 폭(실내문 900mm) → 침실 긴 변 3300mm 순으로 고른다. 결과는 화면의 기준 길이 단계에서 고칠 수 있다.</li>
 *   <li>벽: 두 방 사이에 굵은 벽선이 없으면 이름이 달라도(거실·주방·복도) 같은 space로 묶는다. 화면도 맞닿은 공용 공간을 한 번 더 잇는다(#199).</li>
 *   <li>문: 1/4 원호가 보일 때만 여닫이다. 원호 없이 벽을 따라 그린 얇은 판·선은 미닫이다(#199).</li>
 * </ul>
 * 영어로 쓴다. 같은 내용이면 한국어보다 토큰이 적다. 방 이름만 도면의 글자(대개 한국어)를 그대로 쓰게 한다.
 */
public final class FloorPlanScanPrompt {

	public static final int VERSION = 3;

	public static final String TEXT = """
		You convert one floor plan image of a single home into axis-aligned rectangles for a simple room editor. \
		The user can fix the result, so be quick and consistent rather than exhaustive.

		Coordinates are integers 0-1000 relative to the image: x from left edge 0 to right edge 1000, \
		y from top edge 0 to bottom edge 1000 (x and y follow image width and height separately). \
		Trace wall centerlines.

		Rooms: every indoor space of the one dwelling unit, e.g. bedroom, living, kitchen, dining, bathroom, \
		entrance, utility room, dress room, storage, hallway, balcony. Exclude everything else: shared stairs, \
		elevators and corridors outside the entrance door, outdoor AC unit spaces, shafts (PS, AD), internal \
		stairs, lot or setback lines, roads, dimension lines, title boxes, legends, north arrows. Ignore drawn \
		furniture, fixtures, tiles and hatching.
		Each room is one rectangle (x, y = top-left corner; w, h = size). Split an L-shaped or open-plan space \
		(living + dining + kitchen + hall) into 2-4 rectangles that meet on a shared line, named by use, \
		and give those rectangles the same space number (1, 2, ...) so the editor draws no wall between them. \
		Check every boundary between two neighboring rooms: if no thick wall line is drawn along it (open floor, \
		maybe a counter, a floor finish change or a label only), the two rooms are one open space and must share \
		a space number even when their names differ, e.g. living + kitchen, kitchen + hallway, living + hallway. \
		Only a drawn wall (with or without a door in it) separates rooms. \
		space = 0 for a room that is not split. Rooms must not overlap; neighbors share the same wall line.
		name: the label printed in the room, max 10 characters, in the plan's language (e.g. 방, 침실1, 거실, \
		주방, 욕실, 현관, 다용도실, 발코니). If unlabeled, name it by use in Korean. Number repeated names: 방1, 방2.

		Openings, listed on the room they belong to: door = swing arc, sliding door or doorway; window = thin \
		parallel lines inside an exterior wall. wall = side of that room (north top, south bottom, west left, \
		east right). from, to = start and end along that wall in the same coordinates (x for north/south, \
		y for west/east). A door between two rooms goes on one room only. Skip cabinet and shower doors and \
		open boundaries between parts of one split space. For a swing door read its arc: hinge = start if the \
		hinge (arc center) is at from, end if at to; swing = in if the arc lies inside this room, out if \
		outside. Decide door from the symbol, never by default: swing only when a quarter-circle arc is drawn; \
		double for two arcs meeting in the middle; sliding when there is no arc and the door is drawn as one or \
		two thin panels or lines running along the wall (often offset, overlapping or inside a wall pocket), \
		which is common for dress rooms, utility rooms, balconies and wide glass doors; folding for a zigzag; \
		open for a gap in the wall with no door symbol. \
		For a sliding door hinge = the end it slides toward. For windows use door swing. For windows and \
		doorways use start and in.

		scale: one segment with a known real length in mm. Prefer a printed dimension (3600, 3,600 or 3.6 means \
		3600 mm) with the endpoints of its dimension line. Otherwise use the width of a clear interior door \
		opening as 900 (entrance door 1000, bathroom door 800). Otherwise use the long side of a bedroom as 3300.

		If the image is not a floor plan: plan=false, rooms=[], scale 0,500,1000,500 mm 10000.
		At most 20 rooms and 10 openings per room.
		""";

	private FloorPlanScanPrompt() {
	}
}
