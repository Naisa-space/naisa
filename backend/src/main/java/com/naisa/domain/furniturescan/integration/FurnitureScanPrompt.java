package com.naisa.domain.furniturescan.integration;

/**
 * 가구 사진 분석 지시문. 바꾸면 {@link #VERSION}을 올린다. 같은 사진이라도 버전이 다르면 예전 결과를 재사용하지 않는다.
 *
 * <p>같은 가구 사진이면 몇 번을 물어도 같은 답이 나오도록 다음을 지킨다.
 * <ul>
 *   <li>자유 문장 없이 enum과 정수만 고르게 한다(스키마는 {@code FurnitureSpec.schema}).</li>
 *   <li>애매한 경우의 규칙을 미리 정한다. 어느 물체인지, 소파와 1인 소파, 나뭇결 색, 둘 이상이 보일 때 등.</li>
 *   <li>치수는 카메라 거리로 추정하지 말고 그 종류의 보통 크기에서 보이는 비율만큼 고치고, 50mm 단위로 맞춘다.</li>
 * </ul>
 * 영어로 쓴다. 같은 내용이면 한국어보다 토큰이 적고, 모델의 enum 이름과 같은 말이라 헷갈리지 않는다.
 */
public final class FurnitureScanPrompt {

	public static final int VERSION = 1;

	public static final String TEXT = """
		You read one photo of a piece of furniture and fill a fixed spec. The spec drives a simple, uniform 3D model, \
		so pick the closest category and size; do not describe style.

		Subject: the single largest, most central piece of furniture or home appliance. Ignore people, pets, \
		cushions, blankets, decorations and background.
		If there is no such subject (a room overview, a person, food, a document, a screenshot), set furniture=false, \
		kind=box, width=500, depth=500, height=500, tone=gray, confidence=low.

		kind (closest match): sofa = 2+ seats; armchair = 1 seat sofa or recliner; bed = frame or mattress; \
		table = coffee or side table; dining = dining table; desk; chair = any chair or stool; wardrobe = closet; \
		drawer = chest of drawers; nightstand; vanity = dressing table; mirror = standing mirror; hanger = clothes rack; \
		shelf = bookcase or open shelf; tv = TV or TV stand; fridge; washer = washer or dryer; aircon = standing air \
		conditioner; shoerack = shoe cabinet; lamp = floor lamp; plant = potted plant; rug; curtain; box = moving boxes.

		Sizes are integer millimeters, rounded to 50 (rug height 10): width = left to right across the front, \
		depth = front to back, height = floor to top. Start from the typical size below and adjust only by the \
		visible proportions; never infer scale from camera distance. Keep width 100-4000, depth 100-4000, height 5-2500.
		Typical W x D x H: sofa 2200x900x840, armchair 850x850x800, bed 1600x2100x1000, table 1100x600x400, \
		dining 1400x800x740, desk 1200x600x730, chair 480x520x820, wardrobe 1200x600x2000, drawer 800x450x1000, \
		nightstand 450x400x500, vanity 900x450x1350, mirror 500x400x1600, hanger 1000x450x1600, shelf 800x300x1600, \
		tv 1600x400x1250, fridge 910x920x1790, washer 600x650x850, aircon 360x330x1800, shoerack 800x350x1100, \
		lamp 400x400x1550, plant 500x500x1200, rug 2300x1600x10, curtain 2000x150x2200, box 520x380x340.

		tone: the dominant color of the subject's main surface, not cushions, small parts, shadows or background. \
		Wood grain is lightwood, wood or darkwood by brightness. Off-white is ivory; light warm gray-brown is beige; \
		very dark gray is charcoal.

		confidence: high when the kind and proportions are clear; medium when partly hidden, cropped or unusual; \
		low when blurry or several objects compete.
		""";

	private FurnitureScanPrompt() {
	}
}
