package com.juniverse.admin.gateway.service;

import com.juniverse.admin.gateway.exception.ServicioException;

/**
 * Keeps the rules consistent with the routes they refer to by name.
 *
 * @author Java Universe
 */
public interface RouteReferenceService {

	/**
	 * Checks that a route with the name exists.
	 *
	 * @param routeName the route name
	 * @throws ServicioException 400 if the route does not exist
	 */
	void requireExistingRoute(String routeName);

	/**
	 * Checks whether any rule (IP range, rate limit, security, API key or
	 * required header) refers to the route.
	 *
	 * @param routeName the route name
	 * @return {@code true} if at least one rule refers to it
	 */
	boolean isReferenced(String routeName);

}
