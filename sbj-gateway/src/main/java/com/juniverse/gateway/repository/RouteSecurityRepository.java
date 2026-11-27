package com.juniverse.gateway.repository;

import org.springframework.data.repository.Repository;

import com.juniverse.gateway.model.RouteSecurity;

import reactor.core.publisher.Flux;

/**
 * Read-only repository of route security configurations.
 *
 * @author Java Universe
 */
@org.springframework.stereotype.Repository
public interface RouteSecurityRepository extends Repository<RouteSecurity, Long> {

	/**
	 * Finds all the active route security configurations.
	 *
	 * @return the active configurations
	 */
	Flux<RouteSecurity> findAllByActiveTrue();

}
