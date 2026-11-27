package com.juniverse.admin.gateway.enums;

/**
 * Signature algorithms accepted for JWTs.
 *
 * @author Java Universe
 */
public enum JwtAlgorithm {

	/** HMAC with SHA-256; the route stores the shared secret. */
	HS256,

	/** RSA with SHA-256; the route stores the PEM public key. */
	RS256

}
