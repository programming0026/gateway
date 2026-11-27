package com.juniverse.admin.gateway.dto;

import java.util.List;

import com.juniverse.admin.gateway.enums.RouteMethod;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Data to create or update a CORS rule.
 *
 * @param routeName        the route, or null for every route
 * @param allowedOrigins   the origins allowed to call the gateway
 * @param allowedMethods   the methods a browser may use (null or empty = GET, HEAD, POST)
 * @param allowedHeaders   the request headers a browser may send (null = any)
 * @param exposedHeaders   the response headers the browser may read
 * @param allowCredentials whether the browser may send credentials (null = false)
 * @param maxAgeSeconds    seconds a preflight answer may be cached (null = 3600)
 * @param active           whether the rule is active
 * @author Java Universe
 */
@Schema(description = "CORS policy of a route (or of every route): which web pages may call the gateway from a browser")
public record CorsRuleRequestDto(
		@Schema(description = "Route the rule applies to. Empty = every route. The rule of a route replaces the rule for every route",
				example = "project-a")
		@Size(max = 100) String routeName,
		@Schema(description = "Origins (scheme://host[:port], no path) allowed to call the gateway from a browser, or * for any origin",
				example = "[\"https://app.example.com\"]")
		@NotEmpty @Size(max = 20) List<@Pattern(regexp = "^(\\*|https?://[^\\s/,]+)$",
				message = "must be * or an origin such as https://app.example.com") String> allowedOrigins,
		@Schema(description = "HTTP methods a browser may use. Empty = GET, HEAD and POST", example = "[\"GET\", \"POST\"]")
		@Size(max = 7) List<RouteMethod> allowedMethods,
		@Schema(description = "Request headers a browser may send, or * for any. Empty = any", example = "[\"Authorization\", \"Content-Type\"]")
		@Size(max = 30) List<@Pattern(regexp = "^(\\*|[A-Za-z0-9-]{1,100})$",
				message = "must be * or a header name") String> allowedHeaders,
		@Schema(description = "Response headers the browser may read besides the basic ones", example = "[\"X-Correlation-Id\"]")
		@Size(max = 30) List<@Pattern(regexp = "^[A-Za-z0-9-]{1,100}$", message = "must be a header name") String> exposedHeaders,
		@Schema(description = "Whether the browser may send credentials (cookies, Authorization header). It cannot be combined with the * origin. Defaults to false",
				example = "false")
		Boolean allowCredentials,
		@Schema(description = "Seconds a browser may cache the answer of a preflight request. Defaults to 3600", example = "3600")
		@Min(0) @Max(86400) Integer maxAgeSeconds,
		@Schema(description = "Whether the rule is active. Defaults to true on create and keeps the current value on update",
				example = "true")
		Boolean active) {

	/**
	 * Credentials cannot be allowed for any origin: browsers reject that combination.
	 *
	 * @return true when the combination is valid
	 */
	@Schema(hidden = true)
	@AssertTrue(message = "allowCredentials cannot be combined with the * origin: list the origins")
	public boolean isCredentialsConsistent() {
		return !Boolean.TRUE.equals(allowCredentials) || allowedOrigins == null || !allowedOrigins.contains("*");
	}
}
