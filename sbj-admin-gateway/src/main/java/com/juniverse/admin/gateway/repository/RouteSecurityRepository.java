package com.juniverse.admin.gateway.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.juniverse.admin.gateway.model.RouteSecurity;

/**
 * Repository of route security configurations.
 *
 * @author Java Universe
 */
public interface RouteSecurityRepository extends JpaRepository<RouteSecurity, Long> {

	/**
	 * Finds the security configurations of a route.
	 *
	 * @param routeName the route name
	 * @param pageable  the page request
	 * @return the page of configurations
	 */
	Page<RouteSecurity> findByRouteName(String routeName, Pageable pageable);

	/**
	 * Checks whether a route has a security configuration.
	 *
	 * @param routeName the route name
	 * @return {@code true} if it has one
	 */
	boolean existsByRouteName(String routeName);

	/**
	 * Checks whether another configuration (with a different id) belongs to the route.
	 *
	 * @param routeName the route name
	 * @param id        the id to exclude
	 * @return {@code true} if another configuration belongs to the route
	 */
	boolean existsByRouteNameAndIdNot(String routeName, Long id);

}
