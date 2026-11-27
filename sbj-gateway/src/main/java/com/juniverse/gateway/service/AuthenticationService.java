package com.juniverse.gateway.service;

import org.springframework.web.server.ServerWebExchange;

import com.juniverse.gateway.enums.AuthMode;

import reactor.core.publisher.Mono;

/**
 * Authenticates a request according to the mode configured for its route.
 *
 * @author Java Universe
 */
public interface AuthenticationService {

	/**
	 * Authenticates the request.
	 *
	 * @param exchange  the exchange
	 * @param routeName the matched route name
	 * @return an empty Mono if the request may continue; otherwise it errors with a
	 *         {@code ServicioException} (401 invalid or missing credentials, 503
	 *         the credentials could not be validated, 500 bad route configuration)
	 */
	Mono<Void> authenticate(ServerWebExchange exchange, String routeName);

	/**
	 * Authenticates the request with the mode an endpoint chose for itself instead of the one of its route
	 * (the key and the algorithm of the JWTs are always those of the route).
	 *
	 * @param exchange  the exchange
	 * @param routeName the matched route name
	 * @param override  the mode of the endpoint
	 * @return an empty Mono if the request may continue; otherwise it errors as {@link #authenticate(ServerWebExchange, String)}
	 */
	Mono<Void> authenticate(ServerWebExchange exchange, String routeName, AuthMode override);

}
