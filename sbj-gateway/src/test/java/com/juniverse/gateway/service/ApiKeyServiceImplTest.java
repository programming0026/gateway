package com.juniverse.gateway.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.juniverse.gateway.model.ApiKey;
import com.juniverse.gateway.repository.ApiKeyRepository;
import com.juniverse.gateway.util.HashUtils;

import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * Unit tests for {@link ApiKeyServiceImpl}.
 */
public class ApiKeyServiceImplTest {

	private static final Instant NOW = Instant.parse("2026-01-01T12:00:00Z");

	private static final String KEY = "my-secret-key";

	private static final String HASH = HashUtils.sha256Hex(KEY);

	private final ApiKeyRepository repository = mock(ApiKeyRepository.class);

	private final ApiKeyServiceImpl service = new ApiKeyServiceImpl(repository, Clock.fixed(NOW, ZoneOffset.UTC));

	private void stored(LocalDateTime expiration) {
		when(repository.findByKeyHashAndRouteNameAndActiveTrue(HASH, "r"))
				.thenReturn(Mono.just(ApiKey.builder().keyHash(HASH).routeName("r").expirationDatetime(expiration)
						.build()));
	}

	@Test
	public void acceptsKeyWithoutExpiration() {
		stored(null);

		StepVerifier.create(service.isValid("r", KEY)).expectNext(true).verifyComplete();
	}

	@Test
	public void acceptsKeyThatHasNotExpired() {
		stored(LocalDateTime.ofInstant(NOW.plusSeconds(60), ZoneOffset.UTC));

		StepVerifier.create(service.isValid("r", KEY)).expectNext(true).verifyComplete();
	}

	@Test
	public void rejectsExpiredKey() {
		stored(LocalDateTime.ofInstant(NOW.minusSeconds(60), ZoneOffset.UTC));

		StepVerifier.create(service.isValid("r", KEY)).expectNext(false).verifyComplete();
	}

	@Test
	public void rejectsUnknownKeyOrKeyOfAnotherRoute() {
		when(repository.findByKeyHashAndRouteNameAndActiveTrue(HASH, "other")).thenReturn(Mono.empty());

		StepVerifier.create(service.isValid("other", KEY)).expectNext(false).verifyComplete();
	}

}
