package com.juniverse.gateway.service;

import reactor.core.publisher.Mono;

/**
 * Applies the CIDR allow and deny rules to a client IP address.
 *
 * @author Java Universe
 */
public interface IpRangeService {

	/**
	 * Checks whether the client IP address may consume the route.
	 * <ul>
	 * <li>Denied ranges (global and of the route) always win.</li>
	 * <li>If the route has its own allowed ranges the IP must be inside one of
	 * them; otherwise the global allowed ranges (if any) apply.</li>
	 * <li>With no applicable rule the IP is allowed.</li>
	 * <li>When rules apply, an IP that is missing or is not a valid literal is not allowed.</li>
	 * </ul>
	 *
	 * @param routeName the matched route name (null if no route matched: only global rules apply)
	 * @param ipAddress the client IP address (may be null)
	 * @return {@code true} if allowed; it errors if the rules cannot be loaded
	 */
	Mono<Boolean> isAllowed(String routeName, String ipAddress);

}
