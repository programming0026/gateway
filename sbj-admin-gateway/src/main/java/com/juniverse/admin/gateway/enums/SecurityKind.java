package com.juniverse.admin.gateway.enums;

/**
 * What the gateway can do with a security scheme of an OpenAPI document.
 *
 * @author Java Universe
 */
public enum SecurityKind {

	/** An API key sent in a header: the gateway supports it. */
	API_KEY,
	/** Bearer token, OAuth2 or OpenID Connect: the gateway needs the key of the JWTs, which the document does not have. */
	JWT,
	/** Basic authentication, or a key in the query or a cookie: the gateway does not support it. */
	UNSUPPORTED
}
