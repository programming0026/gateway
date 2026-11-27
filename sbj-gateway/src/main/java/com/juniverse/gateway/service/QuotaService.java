package com.juniverse.gateway.service;

import com.juniverse.gateway.dto.QuotaConfigDto;
import com.juniverse.gateway.dto.QuotaResultDto;

import reactor.core.publisher.Mono;

/**
 * Daily and monthly quota of each authenticated caller (API key or JWT subject) on a route. Unlike
 * the rate limit, which smooths the traffic, a quota caps the total of a period (UTC days and months).
 *
 * @author Java Universe
 */
public interface QuotaService {

	/**
	 * Consumes one request of the quota of the caller on the route.
	 *
	 * @param routeName the route name
	 * @param identity  the identity of the caller
	 * @return the result; empty when the route has no quota (a failing store allows the request)
	 */
	Mono<QuotaResultDto> consume(String routeName, String identity);

	/**
	 * Consumes one request of the quota of a scope (a route, or an endpoint of it), with a quota that is
	 * given instead of the one of the route.
	 *
	 * @param scope    where the counters live, e.g. {@code route/endpointKey}
	 * @param identity the identity of the caller
	 * @param quota    the quota
	 * @return the result (never an error)
	 */
	Mono<QuotaResultDto> consume(String scope, String identity, QuotaConfigDto quota);
}
