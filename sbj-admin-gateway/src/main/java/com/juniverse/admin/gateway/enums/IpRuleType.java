package com.juniverse.admin.gateway.enums;

/**
 * Type of an IP range rule.
 *
 * @author Java Universe
 */
public enum IpRuleType {

	/** Only the clients inside the allowed ranges can consume the route. */
	ALLOW,

	/** The clients inside the denied ranges can never consume the route. */
	DENY

}
