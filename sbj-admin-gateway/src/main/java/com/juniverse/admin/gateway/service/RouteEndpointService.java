package com.juniverse.admin.gateway.service;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import com.juniverse.admin.gateway.dto.RouteEndpointDto;
import com.juniverse.admin.gateway.dto.RouteEndpointRequestDto;

/**
 * Keeps the endpoints of the routes.
 *
 * @author Java Universe
 */
public interface RouteEndpointService {

	/**
	 * Finds the endpoints of some routes.
	 *
	 * @param routeNames the route names
	 * @return the endpoints by route name, in the order they are matched; a route without endpoints is not in the map
	 */
	Map<String, List<RouteEndpointDto>> findByRoutes(Collection<String> routeNames);

	/**
	 * Replaces the endpoints of a route.
	 *
	 * @param previousName the name the route had (the endpoints under it are removed), or null
	 * @param routeName    the name of the route
	 * @param endpoints    the new endpoints; empty leaves the route without endpoints
	 * @return the saved endpoints
	 */
	List<RouteEndpointDto> replace(String previousName, String routeName, List<RouteEndpointRequestDto> endpoints);

	/**
	 * Deletes the endpoints of a route.
	 *
	 * @param routeName the name of the route
	 */
	void deleteByRoute(String routeName);
}
