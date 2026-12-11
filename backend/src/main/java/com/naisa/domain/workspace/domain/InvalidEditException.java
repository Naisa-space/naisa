package com.naisa.domain.workspace.domain;

/** 저장할 수 없는 편집 */
public class InvalidEditException extends RuntimeException {

	public InvalidEditException(String message) {
		super(message);
	}

	public InvalidEditException(String message, Throwable cause) {
		super(message, cause);
	}
}
