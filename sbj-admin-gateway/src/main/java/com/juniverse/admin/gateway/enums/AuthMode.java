package com.juniverse.admin.gateway.enums;

/**
 * Authentication mode required by a route.
 *
 * @author Java Universe
 */
public enum AuthMode {

	/** No authentication required. */
	NONE,

	/** A valid API key is required. */
	API_KEY,

	/** A valid JWT is required. */
	JWT,

	/** A valid API key or a valid JWT is required (the API key is used when its header is present). */
	API_KEY_OR_JWT

}
