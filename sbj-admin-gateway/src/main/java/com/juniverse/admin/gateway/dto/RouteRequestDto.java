package com.juniverse.admin.gateway.dto;

import java.util.List;

import com.juniverse.admin.gateway.enums.RouteMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Data to create or update a route.
 *
 * @param name the route name
 * @param path the path predicate (not needed when {@code endpoints} are sent)
 * @param uri  the target service
 * @param enabled whether the gateway loads the route (null = true)
 * @param methods the allowed HTTP methods (null or empty = all)
 * @param stripPrefix the path segments removed before forwarding (null = 0)
 * @param responseTimeoutMs the response timeout of the target (null = default)
 * @param retries the retries of a failed GET, HEAD or OPTIONS (null = 0)
 * @param circuitBreakerEnabled whether a circuit breaker protects the target (null = false)
 * @param prefix the path prefix of the endpoints, e.g. /project-a (null = none)
 * @param targetPrefix the path added in front of what is forwarded to the service, e.g. /api (null = none)
 * @param endpoints the paths the route exposes, each with its methods; when sent, they replace {@code path} and {@code methods}
 * @author Java Universe
 */
@Schema(description = "Data to create or update a route")
public record RouteRequestDto(
		@Schema(description = "Unique route name. The rules of the route (rate limit, security, API keys, ...) refer to it",
				example = "project-a")
		@NotBlank @Size(max = 100) String name,
		@Schema(description = "Path predicate (Ant style). Several patterns can be listed separated by commas: the route then exposes only those paths of the service. The path is forwarded to the target as is, unless path segments are stripped",
				example = "/project-a/**")
		@Size(max = 255) @Pattern(regexp = "^/[^\\s,]*(,/[^\\s,]*)*$",
				message = "must start with / and contain no spaces; separate several paths with commas") String path,
		@Schema(description = "Target service URI (http, https, ws, wss or lb)", example = "http://project-a:8080")
		@NotBlank @Size(max = 255) @Pattern(regexp = "^(https?|wss?|lb)://\\S+$",
				message = "must be an http, https, ws, wss or lb URI") String uri,
		@Schema(description = "Whether the gateway loads the route. A disabled route answers 404. Defaults to true",
				example = "true")
		Boolean enabled,
		@Schema(description = "HTTP methods the route accepts; any other method answers 404. Empty = all methods",
				example = "[\"GET\", \"POST\"]")
		@Size(max = 7) List<RouteMethod> methods,
		@Schema(description = "Leading path segments removed before forwarding: with /project-a/** and 1 the target receives /orders instead of /project-a/orders. Defaults to 0",
				example = "1")
		@Min(0) @Max(10) Integer stripPrefix,
		@Schema(description = "Maximum time in milliseconds to wait for the response of the target. Empty = the gateway default",
				example = "5000")
		@Min(100) @Max(300000) Integer responseTimeoutMs,
		@Schema(description = "Times a failed GET, HEAD or OPTIONS is retried (502, 503, 504 or a connection error). Other methods are never retried, so a payment is not charged twice. Defaults to 0",
				example = "2")
		@Min(0) @Max(5) Integer retries,
		@Schema(description = "Protects the target with a circuit breaker: after too many failures (500, 502, 503, 504, timeouts) the gateway answers 503 at once for a while instead of calling it. Defaults to false",
				example = "true")
		Boolean circuitBreakerEnabled,
		@Schema(description = "Path prefix shared by the endpoints, e.g. /placeholder. It is removed before calling the service, so the service receives the path of the endpoint. Empty = no prefix",
				example = "/placeholder")
		@Size(max = 200) @Pattern(regexp = "^(/[A-Za-z0-9._~-]+)*$",
				message = "must look like /placeholder (letters, digits, dots, dashes and underscores)") String prefix,
		@Schema(description = "Paths the route exposes, each with its own methods. Anything else answers 404. When sent, path and methods are ignored")
		@Size(max = 100) @Valid List<RouteEndpointRequestDto> endpoints,
		@Schema(description = "Path added in front of the path sent to the service, after the prefix is removed: with the prefix /jsonmock and the target prefix /api, /jsonmock/countries reaches the service as /api/countries. Empty = nothing is added",
				example = "/api")
		@Size(max = 200) @Pattern(regexp = "^(/[A-Za-z0-9._~-]+)*$",
				message = "must look like /api (letters, digits, dots, dashes and underscores)") String targetPrefix) {

	/**
	 * Creates a route request that does not add a path in front of what it forwards.
	 *
	 * @param name                  the route name
	 * @param path                  the path predicate
	 * @param uri                   the target service
	 * @param enabled               whether the gateway loads the route
	 * @param methods               the allowed HTTP methods
	 * @param stripPrefix           the path segments removed before forwarding
	 * @param responseTimeoutMs     the response timeout of the target
	 * @param retries               the retries of a failed idempotent request
	 * @param circuitBreakerEnabled whether a circuit breaker protects the target
	 * @param prefix                the path prefix of the endpoints
	 * @param endpoints             the endpoints
	 */
	public RouteRequestDto(String name, String path, String uri, Boolean enabled, List<RouteMethod> methods,
			Integer stripPrefix, Integer responseTimeoutMs, Integer retries, Boolean circuitBreakerEnabled,
			String prefix, List<RouteEndpointRequestDto> endpoints) {
		this(name, path, uri, enabled, methods, stripPrefix, responseTimeoutMs, retries, circuitBreakerEnabled, prefix,
				endpoints, null);
	}

	/**
	 * Creates a route request without endpoints: the route uses {@code path} and {@code methods}.
	 *
	 * @param name                  the route name
	 * @param path                  the path predicate
	 * @param uri                   the target service
	 * @param enabled               whether the gateway loads the route
	 * @param methods               the allowed HTTP methods
	 * @param stripPrefix           the path segments removed before forwarding
	 * @param responseTimeoutMs     the response timeout of the target
	 * @param retries               the retries of a failed idempotent request
	 * @param circuitBreakerEnabled whether a circuit breaker protects the target
	 */
	public RouteRequestDto(String name, String path, String uri, Boolean enabled, List<RouteMethod> methods,
			Integer stripPrefix, Integer responseTimeoutMs, Integer retries, Boolean circuitBreakerEnabled) {
		this(name, path, uri, enabled, methods, stripPrefix, responseTimeoutMs, retries, circuitBreakerEnabled, null,
				null, null);
	}

	/**
	 * A route needs endpoints or a path.
	 *
	 * @return true when at least one is given
	 */
	@Schema(hidden = true)
	@AssertTrue(message = "send the endpoints, or a path")
	public boolean isPathOrEndpointsGiven() {
		return (endpoints != null && !endpoints.isEmpty()) || (path != null && !path.isBlank());
	}
}
