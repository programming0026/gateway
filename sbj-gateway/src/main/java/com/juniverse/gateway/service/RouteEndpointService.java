package com.juniverse.gateway.service;

import java.util.List;
import java.util.Map;

import com.juniverse.gateway.model.RouteEndpoint;

import reactor.core.publisher.Mono;

/**
 * Provides the endpoints of the routes.
 *
 * @author Java Universe
 */
public interface RouteEndpointService {

	/**
	 * Loads the endpoints of every route. It reads the database each time (the routes are built when
	 * they are refreshed, not per request).
	 *
	 * @return the endpoints (enabled or not) by route name; a route that is not in the map has no
	 *         endpoints and uses its own path and methods. Never an error: if the endpoints cannot be
	 *         loaded the error is passed on, so the routes are not built with a wrong exposure
	 */
	Mono<Map<String, List<RouteEndpoint>>> findAll();
}
