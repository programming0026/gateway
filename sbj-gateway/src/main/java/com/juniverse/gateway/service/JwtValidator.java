package com.juniverse.gateway.service;

import com.juniverse.gateway.dto.RouteSecurityConfigDto;
import com.juniverse.gateway.exception.ServicioException;

/**
 * Validates JWTs.
 *
 * @author Java Universe
 */
public interface JwtValidator {

	/**
	 * Validates the signature, the algorithm and the time claims of a JWT.
	 *
	 * @param token  the compact serialized JWT
	 * @param config    the route configuration with the algorithm and key
	 * @param routeName the name of the route that is being called
	 * @throws ServicioException 401 if the token is not valid, 500 if the route
	 *                           key is not properly configured
	 */
	void validate(String token, RouteSecurityConfigDto config, String routeName);

}
