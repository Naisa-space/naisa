package com.naisa.global.exception;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.naisa.global.response.ApiResponse;

import jakarta.validation.ConstraintViolationException;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
	public ResponseEntity<ApiResponse<Void>> handleUploadSize(Exception e) {
		ErrorCode code = ErrorCode.INQUIRY_PHOTO_TOO_LARGE;
		return ResponseEntity.status(code.getStatus()).body(ApiResponse.fail(code.getCode(), code.getMessage()));
	}

	@ExceptionHandler(org.springframework.web.multipart.support.MissingServletRequestPartException.class)
	public ResponseEntity<ApiResponse<Void>> handleMissingPart(Exception e) {
		ErrorCode code = ErrorCode.INVALID_INPUT;
		return ResponseEntity.badRequest().body(ApiResponse.fail(code.getCode(), code.getMessage()));
	}

	@ExceptionHandler(BusinessException.class)
	public ResponseEntity<ApiResponse<Void>> handleBusiness(BusinessException e) {
		ErrorCode code = e.getErrorCode();
		return ResponseEntity.status(code.getStatus())
			.body(ApiResponse.fail(code.getCode(), e.getMessage()));
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException e) {
		ErrorCode code = ErrorCode.INVALID_INPUT;
		String message = e.getBindingResult().getFieldErrors().stream()
			.findFirst()
			.map(error -> error.getField() + ": " + error.getDefaultMessage())
			.orElse(code.getMessage());
		return ResponseEntity.status(code.getStatus())
			.body(ApiResponse.fail(code.getCode(), message));
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<ApiResponse<Void>> handleConstraintViolation(ConstraintViolationException e) {
		ErrorCode code = ErrorCode.INVALID_INPUT;
		String message = e.getConstraintViolations().stream()
			.findFirst()
			.map(violation -> violation.getMessage())
			.orElse(code.getMessage());
		return ResponseEntity.status(code.getStatus())
			.body(ApiResponse.fail(code.getCode(), message));
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ApiResponse<Void>> handleUnreadableMessage(HttpMessageNotReadableException e) {
		ErrorCode code = ErrorCode.INVALID_INPUT;
		return ResponseEntity.status(code.getStatus())
			.body(ApiResponse.fail(code.getCode(), code.getMessage()));
	}

	@ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
	public ResponseEntity<ApiResponse<Void>> handleRequestParameter(Exception e) {
		ErrorCode code = ErrorCode.INVALID_INPUT;
		return ResponseEntity.status(code.getStatus())
			.body(ApiResponse.fail(code.getCode(), code.getMessage()));
	}

	@ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
	public ResponseEntity<ApiResponse<Void>> handleMissingResource(org.springframework.web.servlet.resource.NoResourceFoundException e) {
		ErrorCode code = ErrorCode.NOT_FOUND;
		return ResponseEntity.status(code.getStatus()).body(ApiResponse.fail(code.getCode(), code.getMessage()));
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception e) {
		log.error("Unhandled exception", e);
		ErrorCode code = ErrorCode.INTERNAL_ERROR;
		return ResponseEntity.status(code.getStatus())
			.body(ApiResponse.fail(code.getCode(), code.getMessage()));
	}
}
