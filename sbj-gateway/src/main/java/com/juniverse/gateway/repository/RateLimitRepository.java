package com.juniverse.gateway.repository;

import org.springframework.data.repository.Repository;

import com.juniverse.gateway.model.RateLimit;

import reactor.core.publisher.Flux;

/**
 * Read-only repository of rate limits. It extends the marker
 * {@link Repository} on purpose so no write operation is exposed.
 *
 * @author Java Universe
 */
@org.springframework.stereotype.Repository
public interface RateLimitRepository extends Repository<RateLimit, Long> {

	/**
	 * Finds all the active rate limits.
	 *
	 * @return the active rate limits
	 */
	Flux<RateLimit> findAllByActiveTrue();

}
