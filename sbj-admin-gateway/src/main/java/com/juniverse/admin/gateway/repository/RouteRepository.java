package com.juniverse.admin.gateway.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.juniverse.admin.gateway.model.Route;

/**
 * Repository of routes.
 *
 * @author Java Universe
 */
public interface RouteRepository extends JpaRepository<Route, Long> {

	/**
	 * Checks whether a route with the name exists.
	 *
	 * @param name the route name
	 * @return {@code true} if it exists
	 */
	boolean existsByName(String name);

	/**
	 * Checks whether another route (with a different id) has the name.
	 *
	 * @param name the route name
	 * @param id   the id to exclude
	 * @return {@code true} if another route has the name
	 */
	boolean existsByNameAndIdNot(String name, Long id);

}
