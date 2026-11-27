package com.juniverse.security.gateway.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.juniverse.security.gateway.dto.ApiKeyRequestDto;
import com.juniverse.security.gateway.dto.ClientRequestDto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

/**
 * Unit tests of the utilities and of the validation of the request DTOs.
 */
public class UtilsAndDtosTest {

	private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

	private <T> Set<String> invalidFields(T dto) {
		return validator.validate(dto).stream().map(ConstraintViolation::getPropertyPath).map(Object::toString)
				.collect(Collectors.toSet());
	}

	@Test
	public void sha256MatchesTheGatewayHash() {
		// The gateway hashes the keys it receives the same way: a key hashed here must be found by the gateway
		assertEquals("2809c93358750a2d9574fc2a2c1f3942c2d7c5b0e70ac2f8dc7e1422272f6fd6",
				HashUtils.sha256Hex("test-api-key-0001"));
	}

	@Test
	public void generatedKeysAndSecretsAreRandom() {
		String key = ApiKeyGenerator.generate();

		assertTrue(key.matches("^sbj_[A-Za-z0-9_-]{43}$"));
		assertNotEquals(key, ApiKeyGenerator.generate());
		assertTrue(SecretGenerator.generate().matches("^[A-Za-z0-9_-]{43}$"));
		assertNotEquals(SecretGenerator.generate(), SecretGenerator.generate());
	}

	@Test
	public void convertsTimesInUtc() {
		Instant instant = Instant.parse("2027-01-01T10:15:30Z");

		assertEquals(instant, TimeUtils.toInstant(TimeUtils.toLocalDateTime(instant)));
	}

	@Test
	public void validatesTheClientRequest() {
		assertTrue(invalidFields(new ClientRequestDto("billing-1", "Billing", Set.of("a"), 3600, null)).isEmpty());
		assertEquals(Set.of("clientId", "clientName", "routes"), invalidFields(new ClientRequestDto("a b", "", Set.of(), null, null)));
		assertEquals(Set.of("accessTokenTtlSeconds"), invalidFields(new ClientRequestDto("billing", "B", Set.of("a"), 5, null)));
		assertEquals(Set.of("accessTokenTtlSeconds"), invalidFields(new ClientRequestDto("billing", "B", Set.of("a"), 999999, null)));
	}

	@Test
	public void validatesTheApiKeyRequest() {
		assertTrue(invalidFields(new ApiKeyRequestDto("payments", null)).isEmpty());
		assertTrue(invalidFields(new ApiKeyRequestDto("payments", Instant.now().plusSeconds(60))).isEmpty());
		assertEquals(Set.of("routeName"), invalidFields(new ApiKeyRequestDto(" ", null)));
		assertEquals(Set.of("expirationDatetime"), invalidFields(new ApiKeyRequestDto("payments", Instant.now().minusSeconds(60))));
	}

}
