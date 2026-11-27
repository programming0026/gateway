package com.juniverse.admin.gateway.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.juniverse.admin.gateway.model.RouteEndpoint;

/**
 * Repository of route endpoints.
 *
 * @author Java Universe
 */
public interface RouteEndpointRepository extends JpaRepository<RouteEndpoint, Long> {

	/**
	 * Finds the endpoints of some routes, in the order they are matched.
	 *
	 * @param routeNames the route names
	 * @return the endpoints
	 */
	List<RouteEndpoint> findByRouteNameInOrderByPositionAscIdAsc(Collection<String> routeNames);

	/**
	 * Checks whether a route has endpoints.
	 *
	 * @param routeName the route name
	 * @return true if it has at least one
	 */
	boolean existsByRouteName(String routeName);

	/**
	 * Deletes the endpoints of a route.
	 *
	 * @param routeName the route name
	 * @return the number of endpoints deleted
	 */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("delete from RouteEndpoint e where e.routeName = :routeName")
	int deleteByRouteName(@Param("routeName") String routeName);
}
