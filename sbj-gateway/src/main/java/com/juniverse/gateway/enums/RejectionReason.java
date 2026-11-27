package com.juniverse.gateway.enums;

/**
 * Policy that rejected a request before it reached the target service. It is the {@code reason}
 * tag of the {@code gateway.rejections} metric.
 *
 * @author Java Universe
 */
public enum RejectionReason {

	/** The IP rules (CIDR allow/deny) rejected the client IP. */
	IP_RULES,
	/** The rate limit of the client IP was exceeded. */
	RATE_LIMIT,
	/** A mandatory header is missing or invalid. */
	HEADERS,
	/** The credentials are missing or invalid. */
	AUTHENTICATION,
	/** The rate limit of the authenticated caller was exceeded. */
	IDENTITY_RATE_LIMIT,
	/** The daily or monthly quota of the authenticated caller is used up. */
	QUOTA
}
