package com.juniverse.security.gateway.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.juniverse.security.gateway.model.Route;

/**
 * Read-only access to the routes of the gateway.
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
	 * Finds which of the given names are routes.
	 *
	 * @param names the names to look for
	 * @return the names that exist
	 */
	@Query("select r.name from Route r where r.name in :names")
	List<String> findExistingNames(@Param("names") Collection<String> names);

}
