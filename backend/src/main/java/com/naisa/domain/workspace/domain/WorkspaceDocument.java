package com.naisa.domain.workspace.domain;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.type.LogicalType;

/** 워크스페이스의 모든 페이지. 편집은 서버가 받은 순서대로 적용하고 같은 속성은 나중 값이 남는다. */
public class WorkspaceDocument {

	private static final int MAX_PAGES = 50;
	/** 페이지를 복제하면 통째로 한 메시지에 담기므로 메시지 상한(262,144자)보다 작게 둔다. */
	private static final int MAX_PAGE_LENGTH = 220_000;
	private static final JsonMapper MAPPER = JsonMapper.builder()
		.enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
		.disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
		.disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
		.withCoercionConfig(LogicalType.Textual, config -> config
			.setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
			.setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
			.setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail))
		.build();

	private final ArrayNode pages;

	private WorkspaceDocument(ArrayNode pages) {
		this.pages = pages;
	}

	public static WorkspaceDocument create() {
		ArrayNode pages = MAPPER.createArrayNode();
		ObjectNode page = pages.addObject();
		page.put("id", UUID.randomUUID().toString());
		page.put("name", "페이지 1");
		page.put("wallpaper", "ivory");
		page.putArray("rooms");
		page.putArray("furniture");
		return new WorkspaceDocument(pages);
	}

	public static WorkspaceDocument parse(String json) {
		return new WorkspaceDocument((ArrayNode) MAPPER.readTree(json));
	}

	public String toJson() {
		return MAPPER.writeValueAsString(pages);
	}

	public JsonNode pages() {
		return pages;
	}

	/** 하나라도 저장할 수 없는 값이면 {@link InvalidEditException}을 던진다. 이때 이 객체는 버려야 한다. */
	public void apply(List<EditOperation> operations) {
		Set<String> changed = new HashSet<>();
		for (EditOperation operation : operations) {
			apply(operation);
			changed.add(operation.pageId());
		}
		if (pages.size() > MAX_PAGES) {
			throw new InvalidEditException("페이지는 " + MAX_PAGES + "개까지 만들 수 있습니다.");
		}
		for (JsonNode page : pages) {
			if (changed.contains(idOf(page))) {
				validate(page);
			}
		}
	}

	private void apply(EditOperation operation) {
		if (operation.target() == EditOperation.Target.page) {
			applyTo(pages, operation, operation.pageId());
			return;
		}
		int index = indexOf(pages, operation.pageId());
		// 그사이 다른 사람이 지운 페이지의 편집은 버린다.
		if (index >= 0) {
			String list = operation.target() == EditOperation.Target.room ? "rooms" : "furniture";
			applyTo((ArrayNode) pages.get(index).get(list), operation, operation.id());
		}
	}

	private void applyTo(ArrayNode items, EditOperation operation, String id) {
		switch (operation.type()) {
			case insert -> insert(items, operation);
			case set -> set(items, operation, id);
			case remove -> {
				int index = indexOf(items, id);
				// 두 사람이 남은 페이지를 동시에 지워도 하나는 남긴다.
				if (index >= 0 && (items != pages || pages.size() > 1)) {
					items.remove(index);
				}
			}
		}
	}

	private void insert(ArrayNode items, EditOperation operation) {
		String id = idOf(operation.value());
		if (items == pages && !operation.pageId().equals(id)) {
			throw new InvalidEditException("페이지 ID가 서로 다릅니다.");
		}
		if (items == pages) {
			validate(operation.value());
		}
		if (indexOf(items, id) >= 0) {
			return;
		}
		int after = operation.after() == null ? -1 : indexOf(items, operation.after());
		boolean append = operation.after() != null && after < 0;
		items.insert(append ? items.size() : after + 1, operation.value().deepCopy());
	}

	private void set(ArrayNode items, EditOperation operation, String id) {
		ObjectNode value = operation.value();
		if (value.has("id") || (items == pages && (value.has("rooms") || value.has("furniture")))) {
			throw new InvalidEditException("바꿀 수 없는 속성입니다.");
		}
		int index = indexOf(items, id);
		if (index < 0) {
			return;
		}
		ObjectNode item = (ObjectNode) items.get(index);
		value.properties().forEach(property -> {
			if (property.getValue().isNull()) {
				item.remove(property.getKey());
			}
			else {
				item.set(property.getKey(), property.getValue());
			}
		});
	}

	private static void validate(JsonNode page) {
		try {
			MAPPER.treeToValue(page, PageContent.class);
		}
		catch (JacksonException exception) {
			throw new InvalidEditException("페이지 형식이 올바르지 않습니다.", exception);
		}
		if (MAPPER.writeValueAsString(page).length() > MAX_PAGE_LENGTH) {
			throw new InvalidEditException("한 페이지에 담을 수 있는 양을 넘었습니다.");
		}
	}

	private static int indexOf(ArrayNode items, String id) {
		for (int index = 0; index < items.size(); index++) {
			if (idOf(items.get(index)).equals(id)) {
				return index;
			}
		}
		return -1;
	}

	private static String idOf(JsonNode item) {
		JsonNode id = item.get("id");
		if (id == null || !id.isString()) {
			throw new InvalidEditException("ID가 필요합니다.");
		}
		return id.stringValue();
	}
}
