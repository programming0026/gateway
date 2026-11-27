package com.juniverse.gateway.dto;

import com.juniverse.gateway.enums.AuthMode;

/**
 * What an endpoint decides for itself instead of using the policy of its route. A {@code null} part is
 * not overridden: it keeps using the policy (and the buckets) of the route.
 *
 * @param key      identifies the endpoint in the buckets of its own limits; stable while its path and methods do not change
 * @param authMode the authentication of the endpoint, or null
 * @param client   the limit per client IP, or null
 * @param identity the limit per API key / JWT subject, or null
 * @param quota    the daily and monthly quota, or null
 * @author Java Universe
 */
public record EndpointPolicyDto(String key, AuthMode authMode, RateLimitConfigDto client, RateLimitConfigDto identity,
		QuotaConfigDto quota) {

	/**
	 * Tells whether the endpoint overrides anything.
	 *
	 * @return true when at least one part is set
	 */
	public boolean isEmpty() {
		return authMode == null && client == null && identity == null && quota == null;
	}
}
