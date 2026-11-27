package com.juniverse.gateway.exception;

import java.time.Instant;

import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.cloud.gateway.support.ServiceUnavailableException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;

import com.juniverse.gateway.dto.ErrorResponseDto;
import com.juniverse.gateway.util.Constants;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

/**
 * Global exception handler. It is a {@link WebExceptionHandler} (and not a
 * {@code @RestControllerAdvice}) because exceptions raised inside gateway
 * filters never reach controller advices.
 *
 * @author Java Universe
 */
@Component
@Order(Constants.EXCEPTION_HANDLER_ORDER)
@Slf4j
public class GlobalExceptionHandler implements WebExceptionHandler {

	/** The object mapper used to write the error body. */
	private final ObjectMapper objectMapper;

	/**
	 * Instantiates a new global exception handler.
	 *
	 * @param objectMapper the object mapper
	 */
	public GlobalExceptionHandler(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	/**
	 * Handles the exception and writes a JSON error response.
	 *
	 * @param exchange the exchange
	 * @param ex       the exception
	 * @return the mono
	 */
	@Override
	public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
		if (exchange.getResponse().isCommitted()) {
			return Mono.error(ex);
		}

		HttpStatusCode status;
		String message;
		if (ex instanceof ServicioException servicioException) {
			status = servicioException.getStatus();
			message = servicioException.getMessage();
			log.warn("Request {} failed with status {}: {}", exchange.getRequest().getPath(), status.value(), message);
		} else if (ex instanceof ResponseStatusException responseStatusException) {
			status = responseStatusException.getStatusCode();
			message = responseStatusException.getReason() != null ? responseStatusException.getReason()
					: HttpStatus.valueOf(status.value()).getReasonPhrase();
			log.warn("Request {} failed with status {}: {}", exchange.getRequest().getPath(), status.value(), message);
		} else if (ex instanceof ServiceUnavailableException) {
			// The circuit breaker of the route is open
			status = HttpStatus.SERVICE_UNAVAILABLE;
			message = Constants.SERVICE_UNAVAILABLE_MESSAGE;
			log.warn("Request {} rejected: the circuit breaker of the route is open", exchange.getRequest().getPath());
		} else if (ex instanceof org.springframework.cloud.gateway.support.TimeoutException) {
			status = HttpStatus.GATEWAY_TIMEOUT;
			message = Constants.SERVICE_TIMEOUT_MESSAGE;
			log.warn("Request {} timed out", exchange.getRequest().getPath());
		} else {
			status = HttpStatus.INTERNAL_SERVER_ERROR;
			message = Constants.INTERNAL_ERROR_MESSAGE;
			log.error("Unexpected error processing request {}", exchange.getRequest().getPath(), ex);
		}

		return writeResponse(exchange, status, message);
	}

	/**
	 * Writes the error response.
	 *
	 * @param exchange the exchange
	 * @param status   the status
	 * @param message  the message
	 * @return the mono
	 */
	private Mono<Void> writeResponse(ServerWebExchange exchange, HttpStatusCode status, String message) {
		ErrorResponseDto body = new ErrorResponseDto(Instant.now(), status.value(),
				HttpStatus.valueOf(status.value()).getReasonPhrase(), message,
				exchange.getRequest().getPath().value());

		exchange.getResponse().setStatusCode(status);
		exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
		DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(objectMapper.writeValueAsBytes(body));
		return exchange.getResponse().writeWith(Mono.just(buffer));
	}

}
