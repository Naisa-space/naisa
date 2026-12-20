package com.naisa.domain.chat.service;

import tools.jackson.databind.JsonNode;

public interface ChatTool {
	/** 공간·배치 Tool이 함께 쓰는 좌표 기준. Tool 정의는 요청마다 가므로 시스템 프롬프트에 한 번만 넣는다. */
	String COORDINATES = "단위는 mm. x는 오른쪽, z는 아래쪽으로 커진다. 방의 x·z는 안쪽 왼쪽 위 모서리, 가구의 x·z는 중심이다. "
		+ "회전은 위에서 본 시계 방향 0·90·180·270이고 0이면 정면이 아래(+z)를 본다. "
		+ "문·창의 offset은 북·남쪽 벽이면 방 왼쪽 끝, 동·서쪽 벽이면 방 위쪽 끝에서 잰다.";
	/**
	 * Tool 결과에서 모델에 보내지 않고 화면에 전달할 부분. {"name": 이벤트 이름, "data": 내용}
	 * 모델은 이 필드를 뺀 결과만 받는다.
	 */
	String CLIENT_EVENT = "clientEvent";

	String name();
	String description();
	JsonNode execute(Context context);

	/**
	 * 모델이 채울 인자의 JSON 스키마. 없으면(null) 인자를 받지 않는다.
	 * 프로젝트·사용자는 인자로 받지 않고 항상 Context에서 정한다.
	 */
	default JsonNode parameters() { return null; }

	/** parameters를 선언한 Tool만 인자와 함께 불린다. */
	default JsonNode execute(Context context, JsonNode arguments) { return execute(context); }

	record Context(Long projectId, Long userId) { }
}
