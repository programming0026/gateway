package com.juniverse.gateway.service;

import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

/**
 * Validates the mandatory headers of a request.
 *
 * @author Java Universe
 */
public interface HeaderValidationService {

	/**
	 * Validates that the request carries the headers required globally and by the route.
	 *
	 * @param exchange  the exchange
	 * @param routeName the matched route name
	 * @return an empty Mono if the request is valid; otherwise it errors with a
	 *         {@code ServicioException} (400 missing or invalid header, 503 the
	 *         rules could not be loaded)
	 */
	Mono<Void> validate(ServerWebExchange exchange, String routeName);

}
