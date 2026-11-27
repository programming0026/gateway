package com.juniverse.gateway.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ResponseStatusException;

import com.juniverse.gateway.util.Constants;

import reactor.test.StepVerifier;
import tools.jackson.databind.json.JsonMapper;

/**
 * Unit tests for {@link GlobalExceptionHandler}.
 */
public class GlobalExceptionHandlerTest {

	private final GlobalExceptionHandler handler = new GlobalExceptionHandler(JsonMapper.builder().build());

	private MockServerWebExchange newExchange() {
		return MockServerWebExchange.from(MockServerHttpRequest.get("/api/test"));
	}

	@Test
	public void servicioExceptionUsesItsStatusAndMessage() {
		MockServerWebExchange exchange = newExchange();

		StepVerifier.create(handler.handle(exchange, new ServicioException("Forbidden here", HttpStatus.FORBIDDEN)))
				.verifyComplete();

		assertEquals(HttpStatus.FORBIDDEN, exchange.getResponse().getStatusCode());
		String body = exchange.getResponse().getBodyAsString().block();
		assertTrue(body.contains("Forbidden here"));
		assertTrue(body.contains("\"status\":403"));
	}

	@Test
	public void responseStatusExceptionKeepsItsStatus() {
		MockServerWebExchange exchange = newExchange();

		StepVerifier.create(handler.handle(exchange, new ResponseStatusException(HttpStatus.NOT_FOUND)))
				.verifyComplete();

		assertEquals(HttpStatus.NOT_FOUND, exchange.getResponse().getStatusCode());
	}

	@Test
	public void unexpectedExceptionReturnsGenericMessage() {
		MockServerWebExchange exchange = newExchange();

		StepVerifier.create(handler.handle(exchange, new IllegalStateException("secret detail")))
				.verifyComplete();

		assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, exchange.getResponse().getStatusCode());
		String body = exchange.getResponse().getBodyAsString().block();
		assertTrue(body.contains(Constants.INTERNAL_ERROR_MESSAGE));
		assertTrue(!body.contains("secret detail"));
	}

	@Test
	public void anOpenCircuitBreakerAnswers503() {
		MockServerWebExchange exchange = newExchange();

		StepVerifier.create(handler.handle(exchange,
				new org.springframework.cloud.gateway.support.ServiceUnavailableException("open"))).verifyComplete();

		assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exchange.getResponse().getStatusCode());
		assertTrue(exchange.getResponse().getBodyAsString().block().contains(Constants.SERVICE_UNAVAILABLE_MESSAGE));
	}

	@Test
	public void aTimeoutOfTheCircuitBreakerAnswers504() {
		MockServerWebExchange exchange = newExchange();

		StepVerifier.create(handler.handle(exchange, new org.springframework.cloud.gateway.support.TimeoutException("slow")))
				.verifyComplete();

		assertEquals(HttpStatus.GATEWAY_TIMEOUT, exchange.getResponse().getStatusCode());
	}

}
