/**
 * [workspace] 워크스페이스 · 멤버 초대 · 권한(공동 편집)
 *
 * <pre>
 * domain/               순수 도메인 모델 · 비즈니스 규칙 (Spring/JPA 의존 X)
 * application/port/in/  UseCase 인터페이스
 * application/port/out/ 외부 의존 인터페이스 (저장소, 외부 API)
 * application/service/  UseCase 구현
 * adapter/in/web/       Controller · Request/Response DTO
 * adapter/out/...       port/out 구현 (persistence, external)
 * </pre>
 */
package com.naisa.workspace;
