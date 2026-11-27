package com.juniverse.security.gateway.exception;

import java.time.Instant;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.juniverse.security.gateway.dto.ErrorResponseDto;
import com.juniverse.security.gateway.dto.FieldErrorDto;
import com.juniverse.security.gateway.util.Constants;

import lombok.extern.slf4j.Slf4j;

/**
 * Converts every failure into an {@link ErrorResponseDto}. It extends
 * {@link ResponseEntityExceptionHandler} so the Spring MVC exceptions (not
 * found, method not allowed, unreadable body, ...) keep their status code.
 *
 * @author Java Universe
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	/**
	 * Handles the business exceptions.
	 *
	 * @param ex      the exception
	 * @param request the request
	 * @return the response
	 */
	@ExceptionHandler(ServicioException.class)
	public ResponseEntity<Object> handleServicioException(ServicioException ex, WebRequest request) {
		log.warn("Request {} failed with status {}: {}", path(request), ex.getStatus().value(), ex.getMessage());
		return build(ex.getStatus(), ex.getMessage(), null, request);
	}

	/**
	 * Handles the database constraint violations (for example a duplicated unique value).
	 *
	 * @param ex      the exception
	 * @param request the request
	 * @return the response
	 */
	@ExceptionHandler(DataIntegrityViolationException.class)
	public ResponseEntity<Object> handleDataIntegrityViolation(DataIntegrityViolationException ex,
			WebRequest request) {
		log.warn("Data integrity violation processing request {}", path(request), ex);
		return build(HttpStatus.CONFLICT, Constants.DATA_INTEGRITY_MESSAGE, null, request);
	}

	/**
	 * Handles any other failure without leaking its detail to the client.
	 *
	 * @param ex      the exception
	 * @param request the request
	 * @return the response
	 */
	@ExceptionHandler(Exception.class)
	public ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
		log.error("Unexpected error processing request {}", path(request), ex);
		return build(HttpStatus.INTERNAL_SERVER_ERROR, Constants.INTERNAL_ERROR_MESSAGE, null, request);
	}

	/**
	 * Handles the invalid request bodies, listing the invalid fields.
	 *
	 * @param ex      the exception
	 * @param headers the headers
	 * @param status  the status
	 * @param request the request
	 * @return the response
	 */
	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<FieldErrorDto> errors = ex.getBindingResult().getFieldErrors().stream()
				.map(this::toFieldError).toList();
		return build(HttpStatus.BAD_REQUEST, Constants.VALIDATION_FAILED_MESSAGE, errors, request);
	}

	/**
	 * Handles the invalid request parameters (for example a page size out of range).
	 *
	 * @param ex      the exception
	 * @param headers the headers
	 * @param status  the status
	 * @param request the request
	 * @return the response
	 */
	@Override
	protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<FieldErrorDto> errors = ex.getParameterValidationResults().stream()
				.flatMap(result -> result.getResolvableErrors().stream()
						.map(error -> new FieldErrorDto(result.getMethodParameter().getParameterName(),
								error.getDefaultMessage())))
				.toList();
		return build(HttpStatus.BAD_REQUEST, Constants.VALIDATION_FAILED_MESSAGE, errors, request);
	}

	/**
	 * Replaces the default body of the Spring MVC exceptions by an
	 * {@link ErrorResponseDto}.
	 *
	 * @param ex      the exception
	 * @param body    the default body
	 * @param headers the headers
	 * @param status  the status
	 * @param request the request
	 * @return the response
	 */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		ResponseEntity<Object> response = build(status, detailOf(body, ex), null, request);
		return new ResponseEntity<>(response.getBody(), headers, status);
	}

	/**
	 * Handles a request body that is missing or cannot be parsed.
	 *
	 * @param ex      the exception
	 * @param headers the headers
	 * @param status  the status
	 * @param request the request
	 * @return the response
	 */
	@Override
	protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		log.warn("Unreadable request body in request {}: {}", path(request), ex.getMessage());
		return build(HttpStatus.BAD_REQUEST, Constants.MALFORMED_BODY_MESSAGE, null, request);
	}

	/**
	 * Builds the response.
	 *
	 * @param status  the status
	 * @param message the message
	 * @param errors  the field errors (may be null)
	 * @param request the request
	 * @return the response
	 */
	private ResponseEntity<Object> build(HttpStatusCode status, String message, List<FieldErrorDto> errors,
			WebRequest request) {
		HttpStatus resolved = HttpStatus.resolve(status.value());
		ErrorResponseDto body = new ErrorResponseDto(Instant.now(), status.value(),
				resolved == null ? "Error" : resolved.getReasonPhrase(), message, path(request), errors);
		return ResponseEntity.status(status).body(body);
	}

	/**
	 * Converts a field error.
	 *
	 * @param error the binding error
	 * @return the DTO
	 */
	private FieldErrorDto toFieldError(FieldError error) {
		return new FieldErrorDto(error.getField(), error.getDefaultMessage());
	}

	/**
	 * Gets the message of a Spring MVC exception.
	 *
	 * @param body the default body
	 * @param ex   the exception
	 * @return the message
	 */
	private String detailOf(Object body, Exception ex) {
		if (body instanceof ProblemDetail problemDetail && problemDetail.getDetail() != null) {
			return problemDetail.getDetail();
		}
		return ex.getMessage();
	}

	/**
	 * Gets the requested path.
	 *
	 * @param request the request
	 * @return the path
	 */
	private String path(WebRequest request) {
		return request instanceof ServletWebRequest servletRequest ? servletRequest.getRequest().getRequestURI()
				: request.getDescription(false);
	}

}
