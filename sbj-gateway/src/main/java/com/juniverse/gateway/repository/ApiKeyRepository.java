package com.juniverse.gateway.repository;

import org.springframework.data.repository.Repository;

import com.juniverse.gateway.model.ApiKey;

import reactor.core.publisher.Mono;

/**
 * Read-only repository of API keys.
 *
 * @author Java Universe
 */
@org.springframework.stereotype.Repository
public interface ApiKeyRepository extends Repository<ApiKey, Long> {

	/**
	 * Finds the active API key with the given hash for the given route.
	 *
	 * @param keyHash   the SHA-256 hash of the key
	 * @param routeName the route name
	 * @return the API key, or empty if there is none
	 */
	Mono<ApiKey> findByKeyHashAndRouteNameAndActiveTrue(String keyHash, String routeName);

}
