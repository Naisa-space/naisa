package com.naisa.domain.workspace.domain;

import tools.jackson.databind.node.ObjectNode;

/**
 * 편집 하나. Frontend의 {@code entities/workspace/lib/operations.ts}와 같은 규칙으로 적용해야 한다.
 *
 * @param id 방이나 가구의 ID. 페이지가 대상이면 쓰지 않는다.
 * @param after 추가할 자리 바로 앞 항목의 ID. 없으면 맨 앞에 넣는다.
 * @param value 추가할 항목 전체 또는 바꿀 속성. 바꿀 때 값이 null이면 그 속성을 지운다.
 */
public record EditOperation(Type type, Target target, String pageId, String id, String after, ObjectNode value) {

	public enum Type {
		insert, set, remove
	}

	public enum Target {
		page, room, furniture
	}

	public EditOperation {
		if (type == null || target == null || pageId == null) {
			throw new InvalidEditException("편집 종류와 대상이 필요합니다.");
		}
		if (type != Type.remove && value == null) {
			throw new InvalidEditException("편집할 값이 필요합니다.");
		}
		if (type != Type.insert && target != Target.page && id == null) {
			throw new InvalidEditException("편집할 항목의 ID가 필요합니다.");
		}
	}
}
