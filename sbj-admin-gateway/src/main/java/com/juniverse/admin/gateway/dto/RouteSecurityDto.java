package com.juniverse.admin.gateway.dto;

import java.time.Instant;

import com.juniverse.admin.gateway.enums.AuthMode;
import com.juniverse.admin.gateway.enums.JwtAlgorithm;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The authentication required by a route. The JWT key is never returned.
 *
 * @param id                   the id
 * @param routeName            the route
 * @param authMode             the authentication mode
 * @param jwtAlgorithm         the JWT algorithm
 * @param jwtKeyConfigured     whether a JWT key is stored
 * @param active               whether the configuration is active
 * @param creationDatetime     when it was created (UTC)
 * @param modificationDatetime when it was last modified (UTC)
 * @author Java Universe
 */
@Schema(description = "The authentication required by a route. The JWT key is never returned")
public record RouteSecurityDto(
		@Schema(description = "Route security id", example = "1") Long id,
		@Schema(description = "Route the configuration applies to", example = "project-a") String routeName,
		@Schema(description = "Authentication required by the route", example = "JWT") AuthMode authMode,
		@Schema(description = "JWT signature algorithm", example = "HS256") JwtAlgorithm jwtAlgorithm,
		@Schema(description = "Whether a JWT key is stored for the route", example = "true") boolean jwtKeyConfigured,
		@Schema(description = "Whether the configuration is active", example = "true") boolean active,
		@Schema(description = "Creation date and time (UTC)") Instant creationDatetime,
		@Schema(description = "Last modification date and time (UTC)") Instant modificationDatetime) {

}
