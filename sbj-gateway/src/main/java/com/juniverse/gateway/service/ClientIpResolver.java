package com.juniverse.gateway.service;

import java.util.Optional;

import org.springframework.web.server.ServerWebExchange;

/**
 * Resolves the IP address of the client that sent a request.
 *
 * @author Java Universe
 */
public interface ClientIpResolver {

	/**
	 * Resolves the client IP address.
	 *
	 * @param exchange the exchange
	 * @return the client IP address, or empty if it cannot be determined
	 */
	Optional<String> resolve(ServerWebExchange exchange);

}
