package com.juniverse.admin.gateway.client;

/**
 * Tells sbj-gateway to reload its routes from the database.
 *
 * @author Java Universe
 */
public interface GatewayRefreshClient {

	/**
	 * Requests a routes refresh. Does nothing if no refresh URL is configured.
	 *
	 * @throws RuntimeException if the gateway cannot be reached or rejects the request
	 */
	void refreshRoutes();

}
