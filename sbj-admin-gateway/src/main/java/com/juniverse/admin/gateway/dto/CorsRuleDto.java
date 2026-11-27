package com.juniverse.admin.gateway.dto;

import java.time.Instant;
import java.util.List;

import com.juniverse.admin.gateway.enums.RouteMethod;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A CORS rule.
 *
 * @param id                   the id
 * @param routeName            the route, or null for every route
 * @param allowedOrigins       the allowed origins
 * @param allowedMethods       the allowed methods
 * @param allowedHeaders       the allowed request headers
 * @param exposedHeaders       the exposed response headers
 * @param allowCredentials     whether credentials are allowed
 * @param maxAgeSeconds        seconds a preflight answer may be cached
 * @param active               whether the rule is active
 * @param creationDatetime     when it was created (UTC)
 * @param modificationDatetime when it was last modified (UTC)
 * @author Java Universe
 */
@Schema(description = "A CORS rule")
public record CorsRuleDto(
		@Schema(description = "Rule id", example = "1") Long id,
		@Schema(description = "Route the rule applies to; null = every route", example = "project-a") String routeName,
		@Schema(description = "Allowed origins") List<String> allowedOrigins,
		@Schema(description = "Allowed HTTP methods") List<RouteMethod> allowedMethods,
		@Schema(description = "Allowed request headers") List<String> allowedHeaders,
		@Schema(description = "Exposed response headers") List<String> exposedHeaders,
		@Schema(description = "Whether credentials are allowed", example = "false") boolean allowCredentials,
		@Schema(description = "Seconds a preflight answer may be cached", example = "3600") int maxAgeSeconds,
		@Schema(description = "Whether the rule is active", example = "true") boolean active,
		@Schema(description = "Creation date and time (UTC)") Instant creationDatetime,
		@Schema(description = "Last modification date and time (UTC)") Instant modificationDatetime) {
}
