package com.juniverse.admin.gateway.util;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.juniverse.admin.gateway.dto.LegacyConversionDto;
import com.juniverse.admin.gateway.dto.RouteEndpointRequestDto;
import com.juniverse.admin.gateway.enums.RouteMethod;
import com.juniverse.admin.gateway.exception.ServicioException;

/**
 * Rules of the endpoints of a route: how the public path is built from the prefix, how many segments
 * the prefix has, and how a route that has only a path becomes endpoints.
 *
 * @author Java Universe
 */
public final class RouteEndpointUtils {

	/** Longest value the {@code route.path} column holds. */
	private static final int MAX_PATH = 255;

	private RouteEndpointUtils() {
	}

	/**
	 * Normalizes a prefix: empty, or starting with a slash and without a trailing one.
	 *
	 * @param prefix the prefix, may be null
	 * @return the prefix
	 */
	public static String normalizePrefix(String prefix) {
		String value = prefix == null ? "" : prefix.trim();
		if (value.isEmpty() || "/".equals(value)) {
			return "";
		}
		if (!value.startsWith("/")) {
			value = "/" + value;
		}
		while (value.endsWith("/")) {
			value = value.substring(0, value.length() - 1);
		}
		return value;
	}

	/**
	 * Number of path segments of a prefix, which is what the gateway removes before forwarding.
	 *
	 * @param prefix the normalized prefix
	 * @return the segments
	 */
	public static int segments(String prefix) {
		return (int) Arrays.stream(prefix.split("/")).filter(part -> !part.isEmpty()).count();
	}

	/**
	 * The path of the route as the gateway matches it: every endpoint with the prefix, comma separated.
	 *
	 * @param prefix    the normalized prefix
	 * @param endpoints the endpoints
	 * @return the path
	 */
	public static String joinPaths(String prefix, List<RouteEndpointRequestDto> endpoints) {
		// Endpoints of one path with different methods list the pattern once
		String joined = endpoints.stream().map(endpoint -> prefix + endpoint.path().trim()).distinct()
				.collect(Collectors.joining(","));
		if (joined.length() > MAX_PATH) {
			throw ServicioException.badRequest(Constants.ROUTE_ENDPOINTS_TOO_LONG_MESSAGE);
		}
		return joined;
	}

	/**
	 * Fails with a 400 when two endpoints have the same path and methods.
	 *
	 * @param endpoints the endpoints
	 */
	public static void requireNoDuplicates(List<RouteEndpointRequestDto> endpoints) {
		Set<String> seen = new HashSet<>();
		for (RouteEndpointRequestDto endpoint : endpoints) {
			List<String> methods = endpoint.methods() == null ? List.of()
					: endpoint.methods().stream().map(RouteMethod::name).sorted().distinct().toList();
			if (!seen.add(endpoint.path().trim() + " " + methods)) {
				throw ServicioException
						.badRequest(String.format(Constants.ROUTE_ENDPOINT_DUPLICATED_FORMAT, endpoint.path().trim()));
			}
		}
	}

	/**
	 * Expresses a route that has only a path and methods as a prefix and endpoints, without changing
	 * what the gateway exposes. The prefix is the first {@code stripPrefix} segments when every pattern
	 * starts with them (and has something after them); otherwise there is no prefix and the patterns are
	 * kept whole. The segments to strip are always kept as the route had them.
	 *
	 * @param path        the path of the route, comma separated patterns
	 * @param methods     the methods of the route, comma separated, or null
	 * @param stripPrefix the segments the route removes
	 * @return the conversion, empty when the route has no path
	 */
	public static Optional<LegacyConversionDto> convertLegacy(String path, String methods, int stripPrefix) {
		List<String> patterns = Arrays.stream(path == null ? new String[0] : path.split(",")).map(String::trim)
				.filter(pattern -> !pattern.isEmpty()).toList();
		if (patterns.isEmpty()) {
			return Optional.empty();
		}
		List<RouteMethod> routeMethods = parseMethods(methods);
		String prefix = commonPrefix(patterns, stripPrefix);
		List<RouteEndpointRequestDto> endpoints = patterns.stream()
				.map(pattern -> new RouteEndpointRequestDto(pattern.substring(prefix.length()), routeMethods, true))
				.toList();
		return Optional.of(new LegacyConversionDto(prefix, stripPrefix, endpoints));
	}

	private static String commonPrefix(List<String> patterns, int stripPrefix) {
		if (stripPrefix <= 0) {
			return "";
		}
		List<String> segments = Arrays.stream(patterns.get(0).split("/")).filter(part -> !part.isEmpty()).toList();
		if (segments.size() < stripPrefix) {
			return "";
		}
		List<String> taken = segments.subList(0, stripPrefix);
		boolean literal = taken.stream().noneMatch(part -> part.contains("*") || part.contains("{") || part.contains("?"));
		String prefix = "/" + String.join("/", taken);
		boolean allShare = patterns.stream().allMatch(pattern -> pattern.startsWith(prefix + "/") && pattern.length() > prefix.length() + 1);
		return literal && allShare ? prefix : "";
	}

	private static List<RouteMethod> parseMethods(String methods) {
		if (methods == null || methods.isBlank()) {
			return List.of();
		}
		return Arrays.stream(methods.split(",")).map(String::trim)
				.filter(name -> Arrays.stream(RouteMethod.values()).anyMatch(method -> method.name().equals(name)))
				.map(RouteMethod::valueOf).toList();
	}
}
