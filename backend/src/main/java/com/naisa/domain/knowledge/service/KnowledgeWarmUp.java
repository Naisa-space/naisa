package com.naisa.domain.knowledge.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/** 서버가 요청을 받기 시작하면 가상 스레드에서 지식 색인을 만든다. 테스트에서는 끈다(naisa.knowledge.warm-up=false). */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "naisa.knowledge", name = "warm-up", havingValue = "true", matchIfMissing = true)
class KnowledgeWarmUp {
	private final KnowledgeSearchService searchService;

	@EventListener(ApplicationReadyEvent.class)
	void warmUp() {
		Thread.ofVirtual().name("knowledge-warm-up").start(searchService::warmUp);
	}
}
