package com.juniverse.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import com.juniverse.gateway.exception.ServicioException;
import com.juniverse.gateway.model.RequiredHeader;
import com.juniverse.gateway.repository.RequiredHeaderRepository;
import com.juniverse.gateway.util.Constants;

import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

/**
 * Unit tests for {@link HeaderValidationServiceImpl}.
 */
public class HeaderValidationServiceImplTest {

	private final RequiredHeaderRepository repository = mock(RequiredHeaderRepository.class);

	private HeaderValidationServiceImpl service(RequiredHeader... rules) {
		when(repository.findAllByActiveTrue()).thenReturn(Flux.just(rules));
		return new HeaderValidationServiceImpl(repository, 60);
	}

	private static RequiredHeader rule(String route, String header, String pattern) {
		return RequiredHeader.builder().routeName(route).headerName(header).valuePattern(pattern).build();
	}

	private MockServerWebExchange exchange(String... headers) {
		MockServerHttpRequest.BaseBuilder<?> request = MockServerHttpRequest.get("/api/test");
		for (int i = 0; i < headers.length; i += 2) {
			request.header(headers[i], headers[i + 1]);
		}
		return MockServerWebExchange.from(request);
	}

	private void assertBadRequest(HeaderValidationServiceImpl service, String route, MockServerWebExchange exchange,
			String message) {
		StepVerifier.create(service.validate(exchange, route)).expectErrorSatisfies(error -> {
			ServicioException ex = (ServicioException) error;
			assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
			assertEquals(message, ex.getMessage());
		}).verify();
	}

	@Test
	public void passesWhenThereAreNoRules() {
		StepVerifier.create(service().validate(exchange(), "a")).verifyComplete();
	}

	@Test
	public void passesWhenTheRequiredHeaderIsPresent() {
		HeaderValidationServiceImpl service = service(rule("a", "X-Tenant-Id", null));

		StepVerifier.create(service.validate(exchange("X-Tenant-Id", "t1"), "a")).verifyComplete();
	}

	@Test
	public void headerNameIsCaseInsensitive() {
		HeaderValidationServiceImpl service = service(rule("a", "x-tenant-id", null));

		StepVerifier.create(service.validate(exchange("X-TENANT-ID", "t1"), "a")).verifyComplete();
	}

	@Test
	public void rejectsMissingHeader() {
		HeaderValidationServiceImpl service = service(rule("a", "X-Tenant-Id", null));

		assertBadRequest(service, "a", exchange(), String.format(Constants.HEADER_MISSING_MESSAGE_FORMAT, "X-Tenant-Id"));
	}

	@Test
	public void rejectsBlankHeader() {
		HeaderValidationServiceImpl service = service(rule("a", "X-Tenant-Id", null));

		assertBadRequest(service, "a", exchange("X-Tenant-Id", "  "),
				String.format(Constants.HEADER_MISSING_MESSAGE_FORMAT, "X-Tenant-Id"));
	}

	@Test
	public void validatesTheValuePatternAgainstTheWholeValue() {
		HeaderValidationServiceImpl service = service(rule("a", "X-Request-Id", "[a-f0-9]{8}"));

		StepVerifier.create(service.validate(exchange("X-Request-Id", "deadbeef"), "a")).verifyComplete();
		assertBadRequest(service, "a", exchange("X-Request-Id", "deadbeef-extra"),
				String.format(Constants.HEADER_INVALID_MESSAGE_FORMAT, "X-Request-Id"));
		assertBadRequest(service, "a", exchange("X-Request-Id", "zzzzzzzz"),
				String.format(Constants.HEADER_INVALID_MESSAGE_FORMAT, "X-Request-Id"));
	}

	@Test
	public void rejectsValuesLongerThanTheLimitWhenAPatternApplies() {
		HeaderValidationServiceImpl service = service(rule("a", "X-Data", ".*"));

		assertBadRequest(service, "a", exchange("X-Data", "x".repeat(Constants.HEADER_VALUE_MAX_LENGTH + 1)),
				String.format(Constants.HEADER_INVALID_MESSAGE_FORMAT, "X-Data"));
	}

	@Test
	public void globalRulesApplyToEveryRouteAndRouteRulesOnlyToTheirs() {
		HeaderValidationServiceImpl service = service(rule(null, "X-Correlation-Id", null),
				rule("a", "X-Tenant-Id", null));

		StepVerifier.create(service.validate(exchange("X-Correlation-Id", "c"), "b")).verifyComplete();
		assertBadRequest(service, "b", exchange(), String.format(Constants.HEADER_MISSING_MESSAGE_FORMAT,
				"X-Correlation-Id"));
		assertBadRequest(service, "a", exchange("X-Correlation-Id", "c"),
				String.format(Constants.HEADER_MISSING_MESSAGE_FORMAT, "X-Tenant-Id"));
	}

	@Test
	public void invalidRegexStillEnforcesPresence() {
		HeaderValidationServiceImpl service = service(rule("a", "X-Tenant-Id", "([unclosed"));

		StepVerifier.create(service.validate(exchange("X-Tenant-Id", "anything"), "a")).verifyComplete();
		assertBadRequest(service, "a", exchange(), String.format(Constants.HEADER_MISSING_MESSAGE_FORMAT, "X-Tenant-Id"));
	}

	@Test
	public void ignoresRulesWithoutHeaderName() {
		HeaderValidationServiceImpl service = service(rule("a", " ", null));

		StepVerifier.create(service.validate(exchange(), "a")).verifyComplete();
	}

	@Test
	public void failsClosedWhenRulesCannotBeLoaded() {
		when(repository.findAllByActiveTrue()).thenReturn(Flux.error(new IllegalStateException("db down")));
		HeaderValidationServiceImpl service = new HeaderValidationServiceImpl(repository, 60);

		StepVerifier.create(service.validate(exchange(), "a")).expectErrorSatisfies(error -> {
			ServicioException ex = (ServicioException) error;
			assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
			assertEquals(Constants.HEADER_VALIDATION_ERROR_MESSAGE, ex.getMessage());
		}).verify();
	}

}
