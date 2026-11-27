package com.juniverse.admin.gateway.dto;

import com.juniverse.admin.gateway.enums.AuthMode;
import com.juniverse.admin.gateway.enums.JwtAlgorithm;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Data to create or update the authentication of a route.
 *
 * @param routeName    the route
 * @param authMode     the authentication mode
 * @param jwtAlgorithm the JWT algorithm (JWT modes)
 * @param jwtKey       the HS256 secret or RS256 public key (JWT modes)
 * @param active       whether the configuration is active
 * @author Java Universe
 */
@Schema(description = "Data to create or update the authentication required by a route")
public record RouteSecurityRequestDto(
		@Schema(description = "Route the configuration applies to. A route can only have one", example = "project-a")
		@NotBlank @Size(max = 100) String routeName,
		@Schema(description = "Authentication required by the route", example = "API_KEY_OR_JWT")
		@NotNull AuthMode authMode,
		@Schema(description = "JWT signature algorithm. Required for the JWT and API_KEY_OR_JWT modes; ignored (and cleared) otherwise",
				example = "RS256")
		JwtAlgorithm jwtAlgorithm,
		@Schema(description = "HS256: shared secret of at least 32 characters. RS256: PEM encoded RSA public key of at least 2048 bits. "
				+ "Write only: it is never returned. On update it can be omitted to keep the current key if the algorithm does not change",
				example = "-----BEGIN PUBLIC KEY-----...-----END PUBLIC KEY-----")
		@Size(max = 8192) String jwtKey,
		@Schema(description = "Whether the configuration is active. Defaults to true on create and keeps the current value on update",
				example = "true")
		Boolean active) {

	/**
	 * Hides the key from logs.
	 *
	 * @return the text representation
	 */
	@Override
	public String toString() {
		return "RouteSecurityRequestDto[routeName=" + routeName + ", authMode=" + authMode + ", jwtAlgorithm="
				+ jwtAlgorithm + ", jwtKey=" + (jwtKey == null ? "null" : "***") + ", active=" + active + "]";
	}

}
