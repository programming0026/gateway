package com.juniverse.gateway.util;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;

import org.springframework.http.HttpMethod;

import com.juniverse.gateway.dto.EndpointPolicyDto;
import com.juniverse.gateway.dto.QuotaConfigDto;
import com.juniverse.gateway.dto.RateLimitConfigDto;
import com.juniverse.gateway.enums.AuthMode;
import com.juniverse.gateway.model.Route;

/**
 * Interprets the optional settings of a {@link Route}. Lenient on purpose: a bad value in the
 * database must not stop the other routes from loading.
 *
 * @author Java Universe
 */
public final class RouteOptionsUtils {

	/** HTTP methods that can be restricted. */
	private static final Set<String> KNOWN_METHODS = Set.of("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS");

	/** Characters of the hash kept as the key of an endpoint. */
	private static final int ENDPOINT_KEY_LENGTH = 12;

	private RouteOptionsUtils() {
	}

	/**
	 * Tells whether the route is loaded. A missing value means enabled.
	 *
	 * @param route the route
	 * @return true when enabled
	 */
	public static boolean isEnabled(Route route) {
		return route.getEnabled() == null || route.getEnabled();
	}

	/**
	 * The policy an endpoint overrides. A pair of values (rate and burst) counts only when both are
	 * positive, as for the limits of a route; a quota counts when it is positive.
	 *
	 * @param endpoint the endpoint
	 * @return the policy, empty when the endpoint uses the one of its route
	 */
	public static java.util.Optional<EndpointPolicyDto> endpointPolicy(com.juniverse.gateway.model.RouteEndpoint endpoint) {
		AuthMode authMode = null;
		if (endpoint.getAuthMode() != null && !endpoint.getAuthMode().isBlank()) {
			try {
				authMode = AuthMode.valueOf(endpoint.getAuthMode().trim().toUpperCase(Locale.ROOT));
			} catch (IllegalArgumentException e) {
				// an unknown mode is ignored: the endpoint uses the one of its route
				authMode = null;
			}
		}
		EndpointPolicyDto policy = new EndpointPolicyDto(endpointKey(endpoint), authMode,
				pair(endpoint.getReplenishRate(), endpoint.getBurstCapacity()),
				pair(endpoint.getIdentityReplenishRate(), endpoint.getIdentityBurstCapacity()),
				quota(endpoint.getDailyQuota(), endpoint.getMonthlyQuota()));
		return policy.isEmpty() ? java.util.Optional.empty() : java.util.Optional.of(policy);
	}

	/**
	 * Key of an endpoint in the buckets of its own limits: a short hash of its path and methods, so editing
	 * other things of the route does not reset its counters.
	 *
	 * @param endpoint the endpoint
	 * @return the key
	 */
	public static String endpointKey(com.juniverse.gateway.model.RouteEndpoint endpoint) {
		String methods = Arrays.stream(parseMethods(endpoint.getMethods())).map(HttpMethod::name).sorted()
				.collect(java.util.stream.Collectors.joining(","));
		return HashUtils.sha256Hex(endpoint.getPath().trim() + "|" + methods).substring(0, ENDPOINT_KEY_LENGTH);
	}

	private static RateLimitConfigDto pair(Integer rate, Integer burst) {
		return rate != null && rate > 0 && burst != null && burst > 0 ? new RateLimitConfigDto(rate, burst) : null;
	}

	private static QuotaConfigDto quota(Long daily, Long monthly) {
		QuotaConfigDto quota = new QuotaConfigDto(daily != null && daily > 0 ? daily : null,
				monthly != null && monthly > 0 ? monthly : null);
		return quota.isActive() ? quota : null;
	}

	/**
	 * Public path of an endpoint: the prefix of its route followed by its own path.
	 *
	 * @param route    the route
	 * @param endpoint the endpoint
	 * @return the path the gateway matches, e.g. {@code /placeholder/posts/**}
	 */
	public static String endpointPath(Route route, com.juniverse.gateway.model.RouteEndpoint endpoint) {
		String prefix = route.getPrefix() == null ? "" : route.getPrefix().trim();
		return prefix + endpoint.getPath().trim();
	}

	/**
	 * Tells whether an endpoint is exposed. A missing value means enabled.
	 *
	 * @param endpoint the endpoint
	 * @return true when enabled
	 */
	public static boolean isEnabled(com.juniverse.gateway.model.RouteEndpoint endpoint) {
		return endpoint.getEnabled() == null || endpoint.getEnabled();
	}

	/**
	 * Splits the path of a route into its patterns: a route may list several, separated by commas
	 * (e.g. {@code /placeholder/posts/**,/placeholder/comments/**}), which is how a route exposes only
	 * some paths of a service.
	 *
	 * @param path the path of the route
	 * @return the patterns, in order, without blanks; never empty for a valid route
	 */
	public static String[] parsePaths(String path) {
		if (path == null) {
			return new String[0];
		}
		return Arrays.stream(path.split(",")).map(String::trim).filter(pattern -> !pattern.isEmpty())
				.toArray(String[]::new);
	}

	/**
	 * Parses the comma separated allowed methods. Unknown names are ignored.
	 *
	 * @param methods the text, may be null
	 * @return the methods; empty means every method
	 */
	public static HttpMethod[] parseMethods(String methods) {
		if (methods == null || methods.isBlank()) {
			return new HttpMethod[0];
		}
		return Arrays.stream(methods.split(","))
				.map(value -> value.trim().toUpperCase(Locale.ROOT))
				.filter(KNOWN_METHODS::contains)
				.distinct()
				.map(HttpMethod::valueOf)
				.toArray(HttpMethod[]::new);
	}

	/**
	 * Number of path segments to strip; never negative.
	 *
	 * @param route the route
	 * @return the number of segments
	 */
	public static int stripPrefix(Route route) {
		return route.getStripPrefix() == null ? 0 : Math.max(0, route.getStripPrefix());
	}

	/**
	 * Path added in front of the forwarded path: blank = none, otherwise it starts with a slash and has no
	 * trailing slash.
	 *
	 * @param route the route
	 * @return the prefix, or an empty text when there is none
	 */
	public static String targetPrefix(Route route) {
		String value = route.getTargetPrefix() == null ? "" : route.getTargetPrefix().trim();
		while (value.endsWith("/")) {
			value = value.substring(0, value.length() - 1);
		}
		if (value.isEmpty()) {
			return "";
		}
		return value.startsWith("/") ? value : "/" + value;
	}

	/**
	 * Retries of a failed idempotent request; never negative and never above the maximum.
	 *
	 * @param route the route
	 * @return the retries
	 */
	public static int retries(Route route) {
		return route.getRetries() == null ? 0 : Math.min(Constants.MAX_ROUTE_RETRIES, Math.max(0, route.getRetries()));
	}

	/**
	 * Tells whether a circuit breaker protects the target of the route.
	 *
	 * @param route the route
	 * @return true when enabled
	 */
	public static boolean isCircuitBreakerEnabled(Route route) {
		return Boolean.TRUE.equals(route.getCircuitBreakerEnabled());
	}

	/**
	 * Response timeout of the target, or -1 when the default applies.
	 *
	 * @param route the route
	 * @return the milliseconds, or -1
	 */
	public static int responseTimeoutMs(Route route) {
		Integer timeout = route.getResponseTimeoutMs();
		return timeout == null || timeout <= 0 ? -1 : timeout;
	}
}
