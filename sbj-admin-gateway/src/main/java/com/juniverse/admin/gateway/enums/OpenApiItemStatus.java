package com.juniverse.admin.gateway.enums;

/**
 * What an import would do with a route.
 *
 * @author Java Universe
 */
public enum OpenApiItemStatus {

	/** The route would be created. */
	NEW,
	/** A route with the same path and methods already exists: it is skipped. */
	EXISTING
}
