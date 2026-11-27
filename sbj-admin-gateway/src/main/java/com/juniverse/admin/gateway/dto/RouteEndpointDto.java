package com.juniverse.admin.gateway.dto;

import java.util.List;

import com.juniverse.admin.gateway.enums.RouteMethod;

import com.juniverse.admin.gateway.enums.AuthMode;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A path a route exposes.
 *
 * @param id      the id
 * @param path    the path, relative to the prefix of the route
 * @param methods the accepted methods (empty = all)
 * @param enabled  whether the endpoint is exposed
 * @param authMode its own authentication, or null when it uses the one of the route
 * @param limits   its own limits and quotas, or null when it uses the ones of the route
 * @author Java Universe
 */
@Schema(description = "A path a route exposes, with the methods it accepts")
public record RouteEndpointDto(
		@Schema(description = "Endpoint id", example = "1") Long id,
		@Schema(description = "Path relative to the prefix of the route", example = "/posts/**") String path,
		@Schema(description = "Accepted methods; empty = all") List<RouteMethod> methods,
		@Schema(description = "Whether the endpoint is exposed", example = "true") boolean enabled,
		@Schema(description = "Own authentication; null = the one of the route", example = "NONE") AuthMode authMode,
		@Schema(description = "Own limits and quotas; null = the ones of the route") EndpointLimitsDto limits) {

	/**
	 * Creates an endpoint that uses the authentication and the limits of its route.
	 *
	 * @param id      the id
	 * @param path    the path
	 * @param methods the accepted methods
	 * @param enabled whether the endpoint is exposed
	 */
	public RouteEndpointDto(Long id, String path, List<RouteMethod> methods, boolean enabled) {
		this(id, path, methods, enabled, null, null);
	}
}
