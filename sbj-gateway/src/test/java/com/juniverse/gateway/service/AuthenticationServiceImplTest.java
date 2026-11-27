package com.juniverse.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import com.juniverse.gateway.dto.RouteSecurityConfigDto;
import com.juniverse.gateway.enums.AuthMode;
import com.juniverse.gateway.enums.JwtAlgorithm;
import com.juniverse.gateway.exception.ServicioException;
import com.juniverse.gateway.util.Constants;

import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * Unit tests for {@link AuthenticationServiceImpl}.
 */
public class AuthenticationServiceImplTest {

	private static final String ROUTE = "project-a";

	private RouteSecurityConfigService configService;

	private ApiKeyService apiKeyService;

	private JwtValidator jwtValidator;

	private AuthenticationServiceImpl service;

	@BeforeEach
	public void setUp() {
		configService = mock(RouteSecurityConfigService.class);
		apiKeyService = mock(ApiKeyService.class);
		jwtValidator = mock(JwtValidator.class);
		service = new AuthenticationServiceImpl(configService, apiKeyService, jwtValidator);
	}

	private void mode(AuthMode mode) {
		when(configService.findByRoute(ROUTE)).thenReturn(
				Mono.just(new RouteSecurityConfigDto(mode, JwtAlgorithm.HS256, "secret")));
	}

	private MockServerWebExchange exchange(String... headers) {
		MockServerHttpRequest.BaseBuilder<?> request = MockServerHttpRequest.get("/api/test");
		for (int i = 0; i < headers.length; i += 2) {
			request.header(headers[i], headers[i + 1]);
		}
		return MockServerWebExchange.from(request);
	}

	private void assertError(Mono<Void> result, HttpStatus status, String message) {
		StepVerifier.create(result).expectErrorSatisfies(error -> {
			ServicioException ex = (ServicioException) error;
			assertEquals(status, ex.getStatus());
			assertEquals(message, ex.getMessage());
		}).verify();
	}

	@Test
	public void noneModeAllowsWithoutCredentials() {
		mode(AuthMode.NONE);

		StepVerifier.create(service.authenticate(exchange(), ROUTE)).verifyComplete();

		verify(apiKeyService, never()).isValid(any(), any());
	}

	@Test
	public void apiKeyModeAcceptsValidKey() {
		mode(AuthMode.API_KEY);
		when(apiKeyService.isValid(ROUTE, "k1")).thenReturn(Mono.just(true));

		StepVerifier.create(service.authenticate(exchange(Constants.API_KEY_HEADER, "k1"), ROUTE)).verifyComplete();
	}

	@Test
	public void apiKeyModeRejectsInvalidKey() {
		mode(AuthMode.API_KEY);
		when(apiKeyService.isValid(ROUTE, "bad")).thenReturn(Mono.just(false));

		assertError(service.authenticate(exchange(Constants.API_KEY_HEADER, "bad"), ROUTE), HttpStatus.UNAUTHORIZED,
				Constants.API_KEY_INVALID_MESSAGE);
	}

	@Test
	public void apiKeyModeRejectsMissingKey() {
		mode(AuthMode.API_KEY);

		assertError(service.authenticate(exchange(), ROUTE), HttpStatus.UNAUTHORIZED,
				Constants.AUTHENTICATION_REQUIRED_MESSAGE);
	}

	@Test
	public void apiKeyModeIgnoresAJwt() {
		mode(AuthMode.API_KEY);

		assertError(service.authenticate(exchange("Authorization", "Bearer abc"), ROUTE), HttpStatus.UNAUTHORIZED,
				Constants.AUTHENTICATION_REQUIRED_MESSAGE);
		verify(jwtValidator, never()).validate(any(), any(), any());
	}

	@Test
	public void apiKeyDatabaseFailureReturnsServiceUnavailable() {
		mode(AuthMode.API_KEY);
		when(apiKeyService.isValid(ROUTE, "k1")).thenReturn(Mono.error(new IllegalStateException("db down")));

		assertError(service.authenticate(exchange(Constants.API_KEY_HEADER, "k1"), ROUTE),
				HttpStatus.SERVICE_UNAVAILABLE, Constants.AUTH_VALIDATION_ERROR_MESSAGE);
	}

	@Test
	public void jwtModeValidatesTheBearerToken() {
		mode(AuthMode.JWT);

		StepVerifier.create(service.authenticate(exchange("Authorization", "Bearer abc.def.ghi"), ROUTE))
				.verifyComplete();

		verify(jwtValidator).validate(any(), any(), any());
	}

	@Test
	public void jwtModeRejectsMissingHeader() {
		mode(AuthMode.JWT);

		assertError(service.authenticate(exchange(), ROUTE), HttpStatus.UNAUTHORIZED,
				Constants.AUTHENTICATION_REQUIRED_MESSAGE);
	}

	@Test
	public void jwtModeRejectsNonBearerScheme() {
		mode(AuthMode.JWT);

		assertError(service.authenticate(exchange("Authorization", "Basic abc"), ROUTE), HttpStatus.UNAUTHORIZED,
				Constants.AUTHENTICATION_REQUIRED_MESSAGE);
	}

	@Test
	public void jwtModePropagatesValidatorErrors() {
		mode(AuthMode.JWT);
		doThrow(new ServicioException(Constants.JWT_EXPIRED_MESSAGE, HttpStatus.UNAUTHORIZED)).when(jwtValidator)
				.validate(any(), any(), any());

		assertError(service.authenticate(exchange("Authorization", "Bearer abc"), ROUTE), HttpStatus.UNAUTHORIZED,
				Constants.JWT_EXPIRED_MESSAGE);
	}

	@Test
	public void eitherModeUsesApiKeyWhenItsHeaderIsPresent() {
		mode(AuthMode.API_KEY_OR_JWT);
		when(apiKeyService.isValid(ROUTE, "k1")).thenReturn(Mono.just(true));

		StepVerifier.create(service.authenticate(exchange(Constants.API_KEY_HEADER, "k1"), ROUTE)).verifyComplete();

		verify(jwtValidator, never()).validate(any(), any(), any());
	}

	@Test
	public void eitherModeUsesJwtWhenThereIsNoApiKey() {
		mode(AuthMode.API_KEY_OR_JWT);

		StepVerifier.create(service.authenticate(exchange("Authorization", "Bearer abc"), ROUTE)).verifyComplete();

		verify(jwtValidator).validate(any(), any(), any());
		verify(apiKeyService, never()).isValid(any(), any());
	}

	@Test
	public void configurationFailureReturnsServiceUnavailable() {
		when(configService.findByRoute(ROUTE)).thenReturn(Mono.error(new IllegalStateException("db down")));

		assertError(service.authenticate(exchange(), ROUTE), HttpStatus.SERVICE_UNAVAILABLE,
				Constants.AUTH_VALIDATION_ERROR_MESSAGE);
	}


	@Test
	public void apiKeyAuthenticationRecordsAnIdentityWithoutTheKey() {
		mode(AuthMode.API_KEY);
		when(apiKeyService.isValid(ROUTE, "k1")).thenReturn(Mono.just(true));
		MockServerWebExchange exchange = exchange(Constants.API_KEY_HEADER, "k1");

		StepVerifier.create(service.authenticate(exchange, ROUTE)).verifyComplete();

		String identity = exchange.getAttribute(Constants.IDENTITY_ATTRIBUTE);
		org.junit.jupiter.api.Assertions.assertEquals(com.juniverse.gateway.util.IdentityUtils.ofApiKey("k1"), identity);
		org.junit.jupiter.api.Assertions.assertFalse(identity.contains("k1"));
	}

	@Test
	public void aRejectedApiKeyRecordsNoIdentity() {
		mode(AuthMode.API_KEY);
		when(apiKeyService.isValid(ROUTE, "bad")).thenReturn(Mono.just(false));
		MockServerWebExchange exchange = exchange(Constants.API_KEY_HEADER, "bad");

		StepVerifier.create(service.authenticate(exchange, ROUTE)).expectError().verify();

		org.junit.jupiter.api.Assertions.assertNull(exchange.getAttribute(Constants.IDENTITY_ATTRIBUTE));
	}

	@Test
	public void noneModeRecordsNoIdentity() {
		mode(AuthMode.NONE);
		MockServerWebExchange exchange = exchange(Constants.API_KEY_HEADER, "k1");

		StepVerifier.create(service.authenticate(exchange, ROUTE)).verifyComplete();

		org.junit.jupiter.api.Assertions.assertNull(exchange.getAttribute(Constants.IDENTITY_ATTRIBUTE));
	}

	@Test
	public void anEndpointCanBePublicInARouteThatNeedsTheApiKey() {
		mode(AuthMode.API_KEY);

		StepVerifier.create(service.authenticate(exchange(), ROUTE, AuthMode.NONE)).verifyComplete();

		verify(apiKeyService, never()).isValid(any(), any());
	}

	@Test
	public void anEndpointCanAskForTheApiKeyInARouteThatIsPublic() {
		mode(AuthMode.NONE);

		assertError(service.authenticate(exchange(), ROUTE, AuthMode.API_KEY), HttpStatus.UNAUTHORIZED,
				Constants.AUTHENTICATION_REQUIRED_MESSAGE);
		when(apiKeyService.isValid(ROUTE, "k1")).thenReturn(Mono.just(true));
		StepVerifier.create(service.authenticate(exchange(Constants.API_KEY_HEADER, "k1"), ROUTE, AuthMode.API_KEY))
				.verifyComplete();
	}

	@Test
	public void withoutAnOverrideTheModeOfTheRouteApplies() {
		mode(AuthMode.API_KEY);

		assertError(service.authenticate(exchange(), ROUTE, null), HttpStatus.UNAUTHORIZED,
				Constants.AUTHENTICATION_REQUIRED_MESSAGE);
	}
}
