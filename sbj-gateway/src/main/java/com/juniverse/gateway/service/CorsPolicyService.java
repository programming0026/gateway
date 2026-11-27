package com.juniverse.gateway.service;

import java.util.Map;

import reactor.core.publisher.Mono;

/**
 * Provides the CORS policy that each route carries in its metadata ({@code cors}), which Spring Cloud
 * Gateway turns into the answer to the preflight requests and the CORS response headers.
 *
 * @author Java Universe
 */
public interface CorsPolicyService {

	/**
	 * Loads the active CORS rules. It is called every time the routes are built, so it reads the
	 * database each time: a change reaches the gateway when the routes are refreshed.
	 *
	 * @return the metadata of each policy by route name; {@code ""} ({@code Constants.GLOBAL_SCOPE})
	 *         holds the rule for every route. Empty (never an error) when there are no rules or they
	 *         cannot be loaded: the routes are then built without CORS policy
	 */
	Mono<Map<String, Map<String, Object>>> findAll();
}
