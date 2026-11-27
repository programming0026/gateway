package com.juniverse.admin.gateway.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.juniverse.admin.gateway.model.RequiredHeader;

/**
 * Repository of required headers.
 *
 * @author Java Universe
 */
public interface RequiredHeaderRepository extends JpaRepository<RequiredHeader, Long> {

	/**
	 * Finds the required headers of a route.
	 *
	 * @param routeName the route name
	 * @param pageable  the page request
	 * @return the page of required headers
	 */
	Page<RequiredHeader> findByRouteName(String routeName, Pageable pageable);

	/**
	 * Checks whether a route has required headers.
	 *
	 * @param routeName the route name
	 * @return {@code true} if there is at least one
	 */
	boolean existsByRouteName(String routeName);

}
