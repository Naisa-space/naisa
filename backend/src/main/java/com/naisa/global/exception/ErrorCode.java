package com.naisa.global.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 공통 에러 코드. 도메인 전용 코드는 같은 형식으로 여기에 추가해요. (예: USER_404)
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

	INVALID_INPUT(HttpStatus.BAD_REQUEST, "COMMON_400", "잘못된 요청입니다."),
	UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "COMMON_401", "로그인이 필요합니다."),
	FORBIDDEN(HttpStatus.FORBIDDEN, "COMMON_403", "권한이 없습니다."),
	SIGNUP_INCOMPLETE(HttpStatus.FORBIDDEN, "USER_403", "가입 정보를 입력해 주세요."),
	SIGNUP_ALREADY_COMPLETED(HttpStatus.CONFLICT, "USER_409", "이미 가입을 완료했습니다."),
	PARTNER_ROLE_REQUIRED(HttpStatus.FORBIDDEN, "AUTH_PARTNER_403", "승인된 이사업체 회원만 사용할 수 있습니다."),
	ADMIN_ROLE_REQUIRED(HttpStatus.FORBIDDEN, "AUTH_ADMIN_403", "관리자만 사용할 수 있습니다."),
	MIBT_INVALID_RESPONSE(HttpStatus.BAD_REQUEST, "MIBT_400", "검사 응답이 올바르지 않습니다."),
	MIBT_RESULT_FORBIDDEN(HttpStatus.FORBIDDEN, "MIBT_403", "검사 결과에 접근할 권한이 없습니다."),
	MIBT_RESULT_NOT_FOUND(HttpStatus.NOT_FOUND, "MIBT_404", "검사 결과를 찾을 수 없습니다."),
	AI_INVALID_REQUEST(HttpStatus.BAD_REQUEST, "AI_400", "질문이 올바르지 않습니다."),
	AI_CONVERSATION_FORBIDDEN(HttpStatus.FORBIDDEN, "AI_403", "이 대화에 접근할 권한이 없습니다."),
	AI_REQUEST_IN_PROGRESS(HttpStatus.CONFLICT, "AI_409", "이 대화에서 다른 답변을 생성하고 있습니다."),
	AI_RATE_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "AI_429", "질문 한도를 초과했습니다. 잠시 후 다시 시도해 주세요."),
	AI_TIMEOUT(HttpStatus.GATEWAY_TIMEOUT, "AI_TIMEOUT", "답변 시간이 초과됐어요. 다시 시도해 주세요."),
	AI_PROVIDER_ERROR(HttpStatus.BAD_GATEWAY, "AI_PROVIDER_ERROR", "AI 답변을 만들지 못했어요. 다시 시도해 주세요."),
	AI_NOT_READY(HttpStatus.SERVICE_UNAVAILABLE, "AI_503", "AI 기능을 사용할 수 있도록 설정되지 않았습니다."),
	PROJECT_CREATE_CONFLICT(HttpStatus.CONFLICT, "PROJECT_409", "이미 사용한 프로젝트 생성 키입니다."),
	PROJECT_FORBIDDEN(HttpStatus.FORBIDDEN, "PROJECT_403", "프로젝트에 접근할 권한이 없습니다."),
	PROJECT_NOT_FOUND(HttpStatus.NOT_FOUND, "PROJECT_404", "프로젝트를 찾을 수 없습니다."),
	MOVING_ITEM_NOT_FOUND(HttpStatus.NOT_FOUND, "MOVING_ITEM_404", "이삿짐 품목을 찾을 수 없습니다."),
	MOVING_ROOM_NOT_FOUND(HttpStatus.NOT_FOUND, "MOVING_ROOM_404", "방을 찾을 수 없습니다."),
	FLOOR_PLAN_IMAGE_INVALID(HttpStatus.BAD_REQUEST, "FLOOR_PLAN_400", "JPG나 PNG 이미지만 올릴 수 있습니다."),
	FLOOR_PLAN_IMAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "FLOOR_PLAN_404", "평면도 이미지를 찾을 수 없습니다."),
	FLOOR_PLAN_IMAGE_CONFLICT(HttpStatus.CONFLICT, "FLOOR_PLAN_409", "같은 이미지 ID에 다른 이미지가 이미 있습니다."),
	FLOOR_PLAN_IMAGE_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "FLOOR_PLAN_413", "평면도 이미지는 10MB 이하여야 합니다."),
	FURNITURE_SCAN_INVALID_IMAGE(HttpStatus.BAD_REQUEST, "FURNITURE_SCAN_400", "JPG나 PNG 사진만 올릴 수 있습니다."),
	FURNITURE_SCAN_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "FURNITURE_SCAN_413", "가구 사진은 10MB 이하여야 합니다."),
	FURNITURE_SCAN_NOT_FOUND(HttpStatus.NOT_FOUND, "FURNITURE_SCAN_404", "사진 분석 작업을 찾을 수 없습니다."),
	FURNITURE_SCAN_DAILY_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "FURNITURE_SCAN_429", "최근 24시간의 사진 분석 한도를 모두 썼어요. 잠시 후 다시 시도해 주세요."),
	FURNITURE_SCAN_BUSY(HttpStatus.SERVICE_UNAVAILABLE, "FURNITURE_SCAN_503", "사진 분석 요청이 많아요. 잠시 후 다시 시도해 주세요."),
	INVITE_NOT_FOUND(HttpStatus.NOT_FOUND, "INVITE_404", "초대 링크를 찾을 수 없습니다. 링크가 바뀌었거나 꺼졌을 수 있습니다."),
	INVITE_PASSWORD_MISMATCH(HttpStatus.FORBIDDEN, "INVITE_403", "초대 비밀번호가 맞지 않습니다."),
	INVITE_LOCKED(HttpStatus.TOO_MANY_REQUESTS, "INVITE_429", "비밀번호를 여러 번 틀려 잠시 참여할 수 없습니다."),
	MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "MEMBER_404", "참여자를 찾을 수 없습니다."),
	MEMBER_OWNER_FIXED(HttpStatus.CONFLICT, "MEMBER_409", "소유자의 역할은 바꾸거나 내보낼 수 없습니다."),
	VERSION_NOT_FOUND(HttpStatus.NOT_FOUND, "VERSION_404", "버전을 찾을 수 없습니다. 오래된 자동 버전은 지워집니다."),
	VERSION_LIMIT(HttpStatus.CONFLICT, "VERSION_409", "이름 붙인 버전을 더 저장할 수 없습니다."),
	SHARE_INVALID_EXPIRY(HttpStatus.BAD_REQUEST, "SHARE_400", "공유 링크 유효기간이 올바르지 않습니다."),
	SHARE_ALREADY_ACTIVE(HttpStatus.CONFLICT, "SHARE_409", "이미 사용 중인 공유 링크가 있습니다."),
	SHARE_NOT_FOUND(HttpStatus.NOT_FOUND, "SHARE_404", "공유 링크를 찾을 수 없습니다."),
	SHARE_EXPIRED(HttpStatus.GONE, "SHARE_EXPIRED", "공유 링크가 만료되었습니다."),
	SHARE_REVOKED(HttpStatus.GONE, "SHARE_REVOKED", "공유 링크가 폐기되었습니다."),
	PARTNER_APPLICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "PARTNER_404", "업체 가입 신청을 찾을 수 없습니다."),
	PARTNER_NOT_APPLICABLE(HttpStatus.CONFLICT, "PARTNER_ROLE_409", "일반 회원만 업체 가입을 신청할 수 있습니다."),
	PARTNER_APPLICATION_LOCKED(HttpStatus.CONFLICT, "PARTNER_409", "심사 중이거나 승인된 신청은 고칠 수 없습니다."),
	PARTNER_BUSINESS_NUMBER_DUPLICATE(HttpStatus.CONFLICT, "PARTNER_BN_409", "이미 등록된 사업자등록번호입니다."),
	PARTNER_SUBMIT_INCOMPLETE(HttpStatus.BAD_REQUEST, "PARTNER_SUBMIT_400", "사업자 정보와 사업자등록증을 모두 등록해야 제출할 수 있습니다."),
	PARTNER_DOCUMENT_INVALID(HttpStatus.BAD_REQUEST, "PARTNER_DOC_400", "PDF, JPG, PNG 파일만 올릴 수 있습니다."),
	PARTNER_DOCUMENT_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "PARTNER_DOC_413", "증빙 파일은 10MB 이하여야 합니다."),
	PARTNER_DOCUMENT_LIMIT(HttpStatus.CONFLICT, "PARTNER_DOC_409", "증빙 파일은 5개까지 올릴 수 있습니다."),
	PARTNER_DOCUMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "PARTNER_DOC_404", "증빙 파일을 찾을 수 없습니다."),
	PARTNER_REVIEW_CONFLICT(HttpStatus.CONFLICT, "PARTNER_REVIEW_409", "이미 다른 결과로 처리된 신청입니다."),
	PARTNER_SUSPENDED(HttpStatus.FORBIDDEN, "PARTNER_SUSPENDED", "서비스 이용이 정지된 업체입니다. 운영팀에 문의해 주세요."),
	PARTNER_NOT_FOUND(HttpStatus.NOT_FOUND, "PARTNER_COMPANY_404", "업체를 찾을 수 없습니다."),
	QUOTE_NOT_FOUND(HttpStatus.NOT_FOUND, "QUOTE_404", "견적 요청을 찾을 수 없습니다."),
	QUOTE_ACTIVE_EXISTS(HttpStatus.CONFLICT, "QUOTE_ACTIVE_409", "이미 진행 중인 견적 요청이 있습니다. 취소한 뒤 다시 요청해 주세요."),
	QUOTE_NOT_EDITABLE(HttpStatus.CONFLICT, "QUOTE_409", "게시했거나 종료된 견적 요청은 고칠 수 없습니다."),
	QUOTE_STATE_CONFLICT(HttpStatus.CONFLICT, "QUOTE_STATE_409", "지금 상태에서는 할 수 없는 작업입니다."),
	QUOTE_INCOMPLETE(HttpStatus.BAD_REQUEST, "QUOTE_INCOMPLETE", "게시에 필요한 정보가 빠졌습니다."),
	QUOTE_SCHEDULE_INVALID(HttpStatus.BAD_REQUEST, "QUOTE_SCHEDULE_400", "이사 날짜가 견적을 받기에 너무 가깝거나 멉니다."),
	OFFER_NOT_FOUND(HttpStatus.NOT_FOUND, "OFFER_404", "견적을 찾을 수 없습니다."),
	OFFER_STATE_CONFLICT(HttpStatus.CONFLICT, "OFFER_STATE_409", "철회했거나 매칭이 끝난 견적은 바꿀 수 없습니다."),
	OFFER_REVISION_CONFLICT(HttpStatus.CONFLICT, "OFFER_REVISION_409", "다른 곳에서 먼저 수정한 견적입니다. 최신 내용을 확인해 주세요."),
	OFFER_DUPLICATE(HttpStatus.CONFLICT, "OFFER_DUPLICATE_409", "이 요청에는 이미 견적을 냈습니다. 낸 견적을 수정해 주세요."),
	OFFER_REQUEST_CLOSED(HttpStatus.CONFLICT, "OFFER_CLOSED_409", "견적 모집이 끝난 요청입니다."),
	OFFER_TOTAL_MISMATCH(HttpStatus.BAD_REQUEST, "OFFER_TOTAL_400", "견적 총액이 비용 항목의 합과 다릅니다."),
	OFFER_VALIDITY_INVALID(HttpStatus.BAD_REQUEST, "OFFER_VALIDITY_400", "견적 유효기간은 오늘부터 이사 예정일까지 고를 수 있습니다."),
	REVIEW_NOT_FOUND(HttpStatus.NOT_FOUND, "REVIEW_404", "리뷰를 찾을 수 없습니다."),
	REVIEW_FORBIDDEN(HttpStatus.FORBIDDEN, "REVIEW_403", "리뷰를 쓴 회원만 고치거나 지울 수 있습니다."),
	REVIEW_HIDDEN(HttpStatus.CONFLICT, "REVIEW_HIDDEN_409", "운영 정책에 따라 숨겨진 리뷰는 고치거나 지울 수 없습니다."),
	REVIEW_EXISTS(HttpStatus.CONFLICT, "REVIEW_409", "이 이사에는 이미 리뷰를 썼습니다. 쓴 리뷰를 수정해 주세요."),
	REVIEW_NOT_COMPLETED(HttpStatus.CONFLICT, "REVIEW_STATE_409", "이사를 마친 뒤에 리뷰를 쓸 수 있습니다."),

	MATCH_NOT_FOUND(HttpStatus.NOT_FOUND, "MATCH_404", "매칭을 찾을 수 없습니다."),
	MATCH_ACTIVE_EXISTS(HttpStatus.CONFLICT, "MATCH_ACTIVE_409", "이미 선택했거나 확정한 업체가 있습니다."),
	MATCH_STATE_CONFLICT(HttpStatus.CONFLICT, "MATCH_STATE_409", "매칭 상태가 바뀌어 처리할 수 없습니다. 최신 상태를 확인해 주세요."),
	MATCH_OFFER_UNAVAILABLE(HttpStatus.CONFLICT, "MATCH_OFFER_409", "지금 선택할 수 없는 견적입니다."),
	MATCH_CONTACT_FORBIDDEN(HttpStatus.FORBIDDEN, "MATCH_CONTACT_403", "매칭이 확정된 당사자만 볼 수 있습니다."),
	NOTIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "NOTIFICATION_404", "알림을 찾을 수 없습니다."),
	REPORT_NOT_FOUND(HttpStatus.NOT_FOUND, "REPORT_404", "신고를 찾을 수 없습니다."),
	REPORT_DUPLICATE(HttpStatus.CONFLICT, "REPORT_409", "이미 신고한 대상입니다. 처리 결과를 기다려 주세요."),
	REPORT_STATE_CONFLICT(HttpStatus.CONFLICT, "REPORT_STATE_409", "이미 다른 결과로 처리된 신고입니다."),
	NOT_FOUND(HttpStatus.NOT_FOUND, "COMMON_404", "대상을 찾을 수 없습니다."),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON_500", "서버 오류가 발생했습니다.");

	private final HttpStatus status;
	private final String code;
	private final String message;
}
