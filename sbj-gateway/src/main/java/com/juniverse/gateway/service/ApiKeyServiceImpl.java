package com.juniverse.gateway.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

import com.juniverse.gateway.model.ApiKey;
import com.juniverse.gateway.repository.ApiKeyRepository;
import com.juniverse.gateway.util.HashUtils;

import lombok.AllArgsConstructor;
import reactor.core.publisher.Mono;

/**
 * Default {@link ApiKeyService}. The key sent by the client is hashed and
 * looked up for the route, so a key of one project is useless on another.
 * The database is queried on every request so a revoked key stops working
 * immediately.
 *
 * @author Java Universe
 */
@Service
@AllArgsConstructor
public class ApiKeyServiceImpl implements ApiKeyService {

	/** The API key repository. */
	private final ApiKeyRepository apiKeyRepository;

	/** The clock. */
	private final Clock clock;

	/**
	 * Checks whether the API key is valid for the route.
	 *
	 * @param routeName the route name
	 * @param rawApiKey the API key as sent by the client
	 * @return {@code true} if the key is valid
	 */
	@Override
	public Mono<Boolean> isValid(String routeName, String rawApiKey) {
		return apiKeyRepository.findByKeyHashAndRouteNameAndActiveTrue(HashUtils.sha256Hex(rawApiKey), routeName)
				.map(this::isNotExpired)
				.defaultIfEmpty(false);
	}

	/**
	 * Checks that the key has not expired.
	 *
	 * @param apiKey the API key
	 * @return {@code true} if it has no expiration or it is in the future
	 */
	private boolean isNotExpired(ApiKey apiKey) {
		LocalDateTime expiration = apiKey.getExpirationDatetime();
		return expiration == null || expiration.isAfter(LocalDateTime.now(clock));
	}

}
