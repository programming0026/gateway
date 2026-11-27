package com.juniverse.gateway.service;

import reactor.core.publisher.Mono;

/**
 * Validates API keys.
 *
 * @author Java Universe
 */
public interface ApiKeyService {

	/**
	 * Checks whether the API key is active, not expired and allowed for the route.
	 *
	 * @param routeName the route name
	 * @param rawApiKey the API key as sent by the client
	 * @return {@code true} if the key is valid
	 */
	Mono<Boolean> isValid(String routeName, String rawApiKey);

}
