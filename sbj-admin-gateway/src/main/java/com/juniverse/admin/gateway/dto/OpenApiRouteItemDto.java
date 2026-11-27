package com.juniverse.admin.gateway.dto;

import java.util.List;

import com.juniverse.admin.gateway.enums.AuthMode;
import com.juniverse.admin.gateway.enums.OpenApiItemStatus;
import com.juniverse.admin.gateway.enums.RouteMethod;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A route an import would create.
 *
 * @param name            the route name
 * @param path            the path predicate
 * @param uri             the service to call
 * @param methods         the accepted methods (empty = all)
 * @param stripPrefix     path segments removed before calling the service
 * @param enabled         whether the route would be enabled
 * @param authMode        the authentication that would be configured, or null for none
 * @param requiredHeaders the required headers that would be created
 * @param status          what the import does with it
 * @param notes           things to know about this route
 * @param prefix          the prefix of the route when it has endpoints, empty otherwise
 * @param endpoints       the endpoints of the route; empty when the route has only a path
 * @author Java Universe
 */
@Schema(description = "A route the import would create")
public record OpenApiRouteItemDto(
		@Schema(description = "Route name", example = "orders") String name,
		@Schema(description = "Path predicate", example = "/orders/**") String path,
		@Schema(description = "Service to call", example = "http://orders:8080") String uri,
		@Schema(description = "Accepted methods; empty = all") List<RouteMethod> methods,
		@Schema(description = "Path segments removed before calling the service", example = "1") int stripPrefix,
		@Schema(description = "Whether the route would be enabled. A route that needs security the gateway cannot infer is created disabled")
		boolean enabled,
		@Schema(description = "Authentication that would be configured; null = none") AuthMode authMode,
		@Schema(description = "Required headers that would be created") List<String> requiredHeaders,
		@Schema(description = "What the import does with it") OpenApiItemStatus status,
		@Schema(description = "Things to know about this route") List<String> notes,
		@Schema(description = "Prefix of the route when it has endpoints; it is removed before calling the service",
				example = "/orders") String prefix,
		@Schema(description = "Endpoints of the route (path relative to the prefix, methods and whether they are enabled). Empty when the route has only a path")
		List<RouteEndpointRequestDto> endpoints) {

	/**
	 * Creates an item of a route that has only a path.
	 *
	 * @param name            the route name
	 * @param path            the path predicate
	 * @param uri             the service to call
	 * @param methods         the accepted methods
	 * @param stripPrefix     path segments removed before calling the service
	 * @param enabled         whether the route would be enabled
	 * @param authMode        the authentication that would be configured
	 * @param requiredHeaders the required headers that would be created
	 * @param status          what the import does with it
	 * @param notes           things to know about this route
	 */
	public OpenApiRouteItemDto(String name, String path, String uri, List<RouteMethod> methods, int stripPrefix,
			boolean enabled, AuthMode authMode, List<String> requiredHeaders, OpenApiItemStatus status,
			List<String> notes) {
		this(name, path, uri, methods, stripPrefix, enabled, authMode, requiredHeaders, status, notes, "", List.of());
	}
}
