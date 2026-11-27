package com.juniverse.admin.gateway.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.juniverse.admin.gateway.model.RateLimit;

/**
 * Repository of rate limits.
 *
 * @author Java Universe
 */
public interface RateLimitRepository extends JpaRepository<RateLimit, Long> {

	/**
	 * Finds the rate limits of a route.
	 *
	 * @param routeName the route name
	 * @param pageable  the page request
	 * @return the page of rate limits
	 */
	Page<RateLimit> findByRouteName(String routeName, Pageable pageable);

	/**
	 * Checks whether a route has a rate limit.
	 *
	 * @param routeName the route name
	 * @return {@code true} if it has one
	 */
	boolean existsByRouteName(String routeName);

	/**
	 * Checks whether another rate limit (with a different id) belongs to the route.
	 *
	 * @param routeName the route name
	 * @param id        the id to exclude
	 * @return {@code true} if another rate limit belongs to the route
	 */
	boolean existsByRouteNameAndIdNot(String routeName, Long id);

}
