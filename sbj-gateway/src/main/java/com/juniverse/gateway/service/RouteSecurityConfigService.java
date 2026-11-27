package com.juniverse.gateway.service;

import com.juniverse.gateway.dto.RouteSecurityConfigDto;

import reactor.core.publisher.Mono;

/**
 * Provides the authentication configuration of each route.
 *
 * @author Java Universe
 */
public interface RouteSecurityConfigService {

	/**
	 * Finds the authentication configuration of a route. If the route has no
	 * active configuration the default one is returned.
	 *
	 * @param routeName the route name
	 * @return the configuration (never empty); it errors if the configuration
	 *         cannot be loaded
	 */
	Mono<RouteSecurityConfigDto> findByRoute(String routeName);

}
