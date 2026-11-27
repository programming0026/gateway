package com.juniverse.gateway.dto;

import com.juniverse.gateway.enums.AuthMode;
import com.juniverse.gateway.enums.JwtAlgorithm;

/**
 * Authentication configuration of a route.
 *
 * @param authMode     the authentication mode
 * @param jwtAlgorithm the JWT signature algorithm (may be null)
 * @param jwtKey       the HS256 secret or RS256 PEM public key (may be null)
 * @author Java Universe
 */
public record RouteSecurityConfigDto(AuthMode authMode, JwtAlgorithm jwtAlgorithm, String jwtKey) {

	/**
	 * Hides the key from logs.
	 *
	 * @return the text representation
	 */
	@Override
	public String toString() {
		return "RouteSecurityConfigDto[authMode=" + authMode + ", jwtAlgorithm=" + jwtAlgorithm + "]";
	}

}
