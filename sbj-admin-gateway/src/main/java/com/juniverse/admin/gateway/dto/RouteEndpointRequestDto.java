package com.juniverse.admin.gateway.dto;

import java.util.List;

import com.juniverse.admin.gateway.enums.RouteMethod;

import io.swagger.v3.oas.annotations.media.Schema;
import com.juniverse.admin.gateway.enums.AuthMode;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * A path a route exposes.
 *
 * @param path    the path (Ant style), relative to the prefix of the route
 * @param methods the accepted methods (null or empty = all)
 * @param enabled  whether the endpoint is exposed (null = true)
 * @param authMode the authentication of this endpoint instead of the one of the route (null = the route's)
 * @param limits   the limits and quotas of this endpoint instead of the route's (null = the route's)
 * @author Java Universe
 */
@Schema(description = "A path a route exposes, with the methods it accepts")
public record RouteEndpointRequestDto(
		@Schema(description = "Path (Ant style) relative to the prefix of the route: with the prefix /placeholder, /posts/** exposes /placeholder/posts/**",
				example = "/posts/**")
		@NotBlank @Size(max = 200) @Pattern(regexp = "^/[^\\s,]*$",
				message = "must start with / and contain no spaces or commas") String path,
		@Schema(description = "Methods this path accepts; any other method answers 404. Empty = all methods",
				example = "[\"GET\", \"POST\"]")
		@Size(max = 7) List<RouteMethod> methods,
		@Schema(description = "Whether the endpoint is exposed. A disabled endpoint answers 404. Defaults to true",
				example = "true")
		Boolean enabled,
		@Schema(description = "Authentication of this endpoint instead of the one of the route, e.g. NONE for a public endpoint of a route that needs the API key. The key and algorithm of the JWTs are those of the route. Empty = the route's",
				example = "NONE")
		AuthMode authMode,
		@Schema(description = "Limits and quotas of this endpoint instead of the ones of the route: a busy endpoint can have its own, so it does not use up the limit of the others. Empty = the route's")
		@Valid EndpointLimitsDto limits) {

	/**
	 * Creates an endpoint that uses the authentication and the limits of its route.
	 *
	 * @param path    the path
	 * @param methods the accepted methods
	 * @param enabled whether the endpoint is exposed
	 */
	public RouteEndpointRequestDto(String path, List<RouteMethod> methods, Boolean enabled) {
		this(path, methods, enabled, null, null);
	}
}
