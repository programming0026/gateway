package com.juniverse.gateway.repository;

import org.springframework.data.repository.Repository;

import com.juniverse.gateway.model.RouteEndpoint;

import reactor.core.publisher.Flux;

/**
 * Read-only repository of route endpoints.
 *
 * @author Java Universe
 */
@org.springframework.stereotype.Repository
public interface RouteEndpointRepository extends Repository<RouteEndpoint, Long> {

	/**
	 * Finds every endpoint, in the order they are matched.
	 *
	 * @return the endpoints
	 */
	Flux<RouteEndpoint> findAllByOrderByPositionAscIdAsc();
}
