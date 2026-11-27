package com.juniverse.admin.gateway.enums;

/**
 * How the operations of an OpenAPI document become routes.
 *
 * @author Java Universe
 */
public enum OpenApiImportMode {

	/**
	 * One route (a service) whose endpoints are the operations of the document: only what the document
	 * declares is exposed, and the route has a single rate limit, security and CORS. The recommended way.
	 */
	ENDPOINTS,
	/** One route for the whole API ({@code /prefix/**}): everything the service offers is exposed. */
	PER_API,
	/** One route for every operation (method and path), so each one can have its own security and headers. */
	PER_OPERATION
}
