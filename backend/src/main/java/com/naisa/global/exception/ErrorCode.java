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
	MIBT_INVALID_RESPONSE(HttpStatus.BAD_REQUEST, "MIBT_400", "검사 응답이 올바르지 않습니다."),
	MIBT_RESULT_FORBIDDEN(HttpStatus.FORBIDDEN, "MIBT_403", "검사 결과에 접근할 권한이 없습니다."),
	MIBT_RESULT_NOT_FOUND(HttpStatus.NOT_FOUND, "MIBT_404", "검사 결과를 찾을 수 없습니다."),
	PROJECT_CREATE_CONFLICT(HttpStatus.CONFLICT, "PROJECT_409", "이미 사용한 프로젝트 생성 키입니다."),
	PROJECT_FORBIDDEN(HttpStatus.FORBIDDEN, "PROJECT_403", "프로젝트에 접근할 권한이 없습니다."),
	PROJECT_NOT_FOUND(HttpStatus.NOT_FOUND, "PROJECT_404", "프로젝트를 찾을 수 없습니다."),
	NOT_FOUND(HttpStatus.NOT_FOUND, "COMMON_404", "대상을 찾을 수 없습니다."),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON_500", "서버 오류가 발생했습니다.");

	private final HttpStatus status;
	private final String code;
	private final String message;
}
