package com.juniverse.admin.gateway.dto;

import java.time.Instant;

import java.util.List;

import com.juniverse.admin.gateway.enums.RouteMethod;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A route.
 *
 * @param id                   the id
 * @param name                 the route name
 * @param path                 the path predicate
 * @param uri                  the target service
 * @param enabled              whether the gateway loads the route
 * @param methods              the allowed HTTP methods (empty = all)
 * @param stripPrefix          the path segments removed before forwarding
 * @param responseTimeoutMs    the response timeout of the target, or null
 * @param retries              the retries of a failed GET, HEAD or OPTIONS
 * @param circuitBreakerEnabled whether a circuit breaker protects the target
 * @param prefix               the path prefix of the endpoints (empty = none)
 * @param targetPrefix         the path added in front of what is forwarded (empty = none)
 * @param endpoints            the paths the route exposes (empty for a route that has only a path)
 * @param creationDatetime     when it was created (UTC)
 * @param modificationDatetime when it was last modified (UTC)
 * @author Java Universe
 */
@Schema(description = "A route of the gateway")
public record RouteDto(
		@Schema(description = "Route id", example = "1") Long id,
		@Schema(description = "Unique route name", example = "project-a") String name,
		@Schema(description = "Path predicate", example = "/project-a/**") String path,
		@Schema(description = "Target service URI", example = "http://project-a:8080") String uri,
		@Schema(description = "Whether the gateway loads the route", example = "true") boolean enabled,
		@Schema(description = "Allowed HTTP methods; empty = all") List<RouteMethod> methods,
		@Schema(description = "Leading path segments removed before forwarding", example = "0") int stripPrefix,
		@Schema(description = "Response timeout of the target in milliseconds; null = the gateway default",
				example = "5000") Integer responseTimeoutMs,
		@Schema(description = "Times a failed GET, HEAD or OPTIONS is retried", example = "2") int retries,
		@Schema(description = "Whether a circuit breaker protects the target", example = "true") boolean circuitBreakerEnabled,
		@Schema(description = "Path prefix of the endpoints; empty = none", example = "/placeholder") String prefix,
		@Schema(description = "Path added in front of the path sent to the service; empty = none", example = "/api")
		String targetPrefix,
		@Schema(description = "Paths the route exposes, each with its methods") List<RouteEndpointDto> endpoints,
		@Schema(description = "Creation date and time (UTC)") Instant creationDatetime,
		@Schema(description = "Last modification date and time (UTC)") Instant modificationDatetime) {

}
