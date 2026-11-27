package com.juniverse.admin.gateway.service;

/**
 * Turns the routes that have only a path and methods into routes with a prefix and endpoints.
 *
 * @author Java Universe
 */
public interface LegacyRouteMigrationService {

	/**
	 * Converts every route that has no endpoints. What the gateway exposes does not change. It is safe
	 * to run it again: routes that already have endpoints are left alone.
	 *
	 * @return the number of routes converted
	 */
	int migrate();
}
