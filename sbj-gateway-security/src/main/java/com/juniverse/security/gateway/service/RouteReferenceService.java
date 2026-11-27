package com.juniverse.security.gateway.service;

import java.util.Collection;

import com.juniverse.security.gateway.exception.ServicioException;

/**
 * Checks the names of the routes against the routes of the gateway.
 *
 * @author Java Universe
 */
public interface RouteReferenceService {

	/**
	 * Checks that every name is the name of an existing route.
	 *
	 * @param routeNames the route names
	 * @throws ServicioException 400 if any of them does not exist
	 */
	void requireExistingRoutes(Collection<String> routeNames);

}
