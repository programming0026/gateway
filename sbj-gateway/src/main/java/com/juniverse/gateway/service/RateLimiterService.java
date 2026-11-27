package com.juniverse.gateway.service;

import com.juniverse.gateway.dto.RateLimitConfigDto;
import com.juniverse.gateway.dto.RateLimitResultDto;

import reactor.core.publisher.Mono;

/**
 * Applies the rate limit of a route to a client.
 *
 * @author Java Universe
 */
public interface RateLimiterService {

	/**
	 * Consumes one token of the bucket that belongs to the route and client.
	 *
	 * @param routeName the route name
	 * @param clientIp  the client IP address
	 * @return the result (never an error: if the limiter is unavailable the
	 *         request is allowed)
	 */
	Mono<RateLimitResultDto> consume(String routeName, String clientIp);

	/**
	 * Consumes one token of the bucket that belongs to the route and an authenticated identity.
	 *
	 * @param routeName the route name
	 * @param identity  the identity of the caller (API key or JWT subject)
	 * @return the result; empty when the route has no identity limit (a failing limiter allows the
	 *         request)
	 */
	Mono<RateLimitResultDto> consumeIdentity(String routeName, String identity);

	/**
	 * Consumes one token of the bucket of a scope (a route, or an endpoint of it) and a client, with a
	 * limit that is given instead of the one of the route.
	 *
	 * @param scope    where the bucket lives, e.g. {@code route/endpointKey}
	 * @param clientIp the client IP address
	 * @param config   the limit
	 * @return the result (never an error: if the limiter is unavailable the request is allowed)
	 */
	Mono<RateLimitResultDto> consume(String scope, String clientIp, RateLimitConfigDto config);

	/**
	 * Consumes one token of the bucket of a scope and an authenticated identity, with a limit that is given.
	 *
	 * @param scope    where the bucket lives
	 * @param identity the identity of the caller
	 * @param config   the limit
	 * @return the result (never an error)
	 */
	Mono<RateLimitResultDto> consumeIdentity(String scope, String identity, RateLimitConfigDto config);

}
