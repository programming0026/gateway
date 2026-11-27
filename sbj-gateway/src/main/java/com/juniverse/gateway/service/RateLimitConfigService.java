package com.juniverse.gateway.service;

import com.juniverse.gateway.dto.RateLimitConfigDto;

import com.juniverse.gateway.dto.QuotaConfigDto;

import reactor.core.publisher.Mono;

/**
 * Provides the rate limit configuration of each route.
 *
 * @author Java Universe
 */
public interface RateLimitConfigService {

	/**
	 * Finds the rate limit configuration of a route. If the route has no
	 * active configuration the default one is returned.
	 *
	 * @param routeName the route name
	 * @return the configuration (never empty, never an error)
	 */
	Mono<RateLimitConfigDto> findByRoute(String routeName);

	/**
	 * Finds the limit applied to each authenticated identity of a route.
	 *
	 * @param routeName the route name
	 * @return the configuration, or empty when the route has no identity limit (or the limits cannot
	 *         be loaded)
	 */
	Mono<RateLimitConfigDto> findIdentityByRoute(String routeName);

	/**
	 * Finds the quota of each authenticated identity of a route.
	 *
	 * @param routeName the route name
	 * @return the quota, or empty when the route has none (or the limits cannot be loaded)
	 */
	Mono<QuotaConfigDto> findQuotaByRoute(String routeName);

}
