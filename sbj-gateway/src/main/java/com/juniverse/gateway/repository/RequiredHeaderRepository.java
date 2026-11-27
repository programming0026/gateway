package com.juniverse.gateway.repository;

import org.springframework.data.repository.Repository;

import com.juniverse.gateway.model.RequiredHeader;

import reactor.core.publisher.Flux;

/**
 * Read-only repository of required headers.
 *
 * @author Java Universe
 */
@org.springframework.stereotype.Repository
public interface RequiredHeaderRepository extends Repository<RequiredHeader, Long> {

	/**
	 * Finds all the active required headers.
	 *
	 * @return the active required headers
	 */
	Flux<RequiredHeader> findAllByActiveTrue();

}
