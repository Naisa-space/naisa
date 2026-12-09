package com.naisa.global.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.naisa.global.response.ApiResponse;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;

class GlobalExceptionHandlerTest {

	private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

	@Test
	void businessExceptionUsesDeclaredStatusAndSafeErrorBody() {
		var response = handler.handleBusiness(new BusinessException(ErrorCode.NOT_FOUND));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
		assertThat(response.getBody()).isEqualTo(ApiResponse.fail("COMMON_404", "대상을 찾을 수 없습니다."));
	}

	@Test
	void constraintViolationReturnsBadRequest() {
		@SuppressWarnings("unchecked")
		ConstraintViolation<Object> violation = mock(ConstraintViolation.class);
		when(violation.getMessage()).thenReturn("1 이상이어야 합니다.");

		var response = handler.handleConstraintViolation(new ConstraintViolationException(Set.of(violation)));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertThat(response.getBody())
			.isEqualTo(ApiResponse.fail("COMMON_400", "1 이상이어야 합니다."));
	}

	@Test
	void unexpectedExceptionDoesNotExposeInternalMessage() {
		var response = handler.handleUnexpected(new IllegalStateException("database password leaked"));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
		assertThat(response.getBody())
			.isEqualTo(ApiResponse.fail("COMMON_500", "서버 오류가 발생했습니다."));
	}
}
