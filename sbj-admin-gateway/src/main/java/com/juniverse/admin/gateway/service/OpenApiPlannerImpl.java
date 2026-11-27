package com.juniverse.admin.gateway.service;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.juniverse.admin.gateway.dto.OpenApiImportRequestDto;
import com.juniverse.admin.gateway.dto.OpenApiPlanDto;
import com.juniverse.admin.gateway.dto.OpenApiRouteItemDto;
import com.juniverse.admin.gateway.dto.RouteEndpointRequestDto;
import com.juniverse.admin.gateway.dto.OpenApiSecurityDecisionDto;
import com.juniverse.admin.gateway.dto.OpenApiTargetDto;
import com.juniverse.admin.gateway.dto.ParsedApiDto;
import com.juniverse.admin.gateway.dto.ParsedOperationDto;
import com.juniverse.admin.gateway.enums.AuthMode;
import com.juniverse.admin.gateway.enums.OpenApiImportMode;
import com.juniverse.admin.gateway.enums.OpenApiItemStatus;
import com.juniverse.admin.gateway.enums.RouteMethod;
import com.juniverse.admin.gateway.enums.SecurityKind;
import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.util.Constants;
import com.juniverse.admin.gateway.util.RouteEndpointUtils;

/**
 * Default {@link OpenApiPlanner}.
 *
 * <p>
 * The gateway route is {@code routePrefix + basePath of the server + path of the operation}; the
 * prefix is removed before calling the service ({@code stripPrefix}), so the service receives
 * {@code basePath + path}, which is what the document describes. A route that needs security the
 * gateway cannot infer (JWT keys, basic authentication) is planned <b>disabled</b>, so the import
 * never publishes it open.
 * </p>
 *
 * @author Java Universe
 */
@Component
public class OpenApiPlannerImpl implements OpenApiPlanner {

	/** Prefix: segments of letters, digits and a few symbols. */
	private static final Pattern PREFIX = Pattern.compile("^(/[A-Za-z0-9._~-]+)*$");

	/** Longest route name. */
	private static final int MAX_NAME = 100;

	/**
	 * Plans the import.
	 *
	 * @param api            the parsed document
	 * @param request        what the user asked for
	 * @param existingNames  the names of the routes that exist
	 * @param existingRoutes the routes that exist
	 * @return the plan
	 */
	@Override
	public OpenApiPlanDto plan(ParsedApiDto api, OpenApiImportRequestDto request, Set<String> existingNames,
			Map<String, String> existingRoutes) {
		if (api.operations().isEmpty()) {
			throw ServicioException.badRequest(Constants.OPENAPI_NO_OPERATIONS_MESSAGE);
		}
		String prefix = normalizePrefix(request.routePrefix());
		OpenApiTargetDto target = target(api.serverUrl(), request.targetUri());
		String publicBase = prefix + target.basePath();
		if (publicBase.isEmpty()) {
			throw ServicioException.badRequest(Constants.OPENAPI_PREFIX_REQUIRED_MESSAGE);
		}
		int stripPrefix = prefix.isEmpty() ? 0 : prefix.substring(1).split("/").length;
		boolean applySecurity = !Boolean.FALSE.equals(request.applySecurity());
		boolean applyHeaders = !Boolean.FALSE.equals(request.applyRequiredHeaders());
		String baseName = slug(request.namePrefix() != null && !request.namePrefix().isBlank() ? request.namePrefix()
				: api.title());

		List<OpenApiRouteItemDto> items = new ArrayList<>();
		Set<String> usedNames = new HashSet<>(existingNames);
		if (request.mode() == OpenApiImportMode.ENDPOINTS) {
			items.add(serviceItem(baseName, existingNames, prefix, stripPrefix, target, api.operations(), applySecurity,
					applyHeaders, existingRoutes));
		} else if (request.mode() == OpenApiImportMode.PER_API) {
			items.add(item(baseName, existingNames, publicBase + "/**", target.uri(), List.of(),
					stripPrefix, securityOf(api.operations(), applySecurity, true), headersOfAll(api.operations(), applyHeaders),
					existingRoutes));
		} else {
			for (ParsedOperationDto operation : api.operations()) {
				OpenApiRouteItemDto item = item(baseName + "-" + operationSlug(operation), usedNames,
						publicBase + operation.path(), target.uri(), List.of(operation.method()), stripPrefix,
						securityOf(List.of(operation), applySecurity, false),
						applyHeaders ? operation.requiredHeaders() : List.of(), existingRoutes);
				usedNames.add(item.name());
				items.add(item);
			}
		}
		if (items.size() > Constants.OPENAPI_MAX_ROUTES) {
			throw ServicioException.badRequest(String.format(Constants.OPENAPI_TOO_MANY_ROUTES_FORMAT, items.size(),
					Constants.OPENAPI_MAX_ROUTES));
		}
		int created = (int) items.stream().filter(item -> item.status() == OpenApiItemStatus.NEW).count();
		return new OpenApiPlanDto(api.title(), api.version(), items, api.warnings(), created, items.size() - created);
	}

	/**
	 * Builds the single route of the {@code ENDPOINTS} mode: the prefix is the one the user asked for (the
	 * gateway removes it), and every endpoint is the base path of the server followed by the path of the
	 * operations, so the service receives exactly what the document describes. The operations of one path
	 * that behave the same share an endpoint (their methods are listed together).
	 *
	 * <ul>
	 * <li>An operation that needs security the gateway cannot infer gets its own endpoint, created
	 * disabled, so it is never exposed open.</li>
	 * <li>When the route asks for the API key, the operations the document leaves public get an endpoint
	 * with its own authentication {@code NONE}: they stay public instead of being protected with the rest.</li>
	 * </ul>
	 */
	private OpenApiRouteItemDto serviceItem(String baseName, Set<String> takenNames, String prefix, int stripPrefix,
			OpenApiTargetDto target, List<ParsedOperationDto> operations, boolean applySecurity, boolean applyHeaders,
			Map<String, String> existingRoutes) {
		List<String> notes = new ArrayList<>();
		List<ParsedOperationDto> usable = new ArrayList<>();
		for (ParsedOperationDto operation : operations) {
			String path = target.basePath() + operation.path();
			if (path.chars().anyMatch(ch -> Character.isWhitespace(ch) || ch == ',')) {
				notes.add("The path " + operation.path() + " has spaces or commas and was not imported");
			} else {
				usable.add(operation);
			}
		}
		List<ParsedOperationDto> exposed = usable.stream().filter(operation -> !needsManualSecurity(operation)).toList();
		int blocked = usable.size() - exposed.size();
		OpenApiSecurityDecisionDto security = exposed.isEmpty()
				? new OpenApiSecurityDecisionDto(null, true, List.of())
				: securityOf(exposed, applySecurity, false);
		// The route asks for the API key: what the document leaves public stays public with its own endpoint
		boolean publicOperationsStayPublic = security.authMode() == AuthMode.API_KEY;

		java.util.Map<String, List<RouteMethod>> methodsByEndpoint = new java.util.LinkedHashMap<>();
		java.util.Map<String, RouteEndpointRequestDto> prototypes = new java.util.LinkedHashMap<>();
		int publicOperations = 0;
		for (ParsedOperationDto operation : usable) {
			boolean enabled = !needsManualSecurity(operation);
			boolean isPublic = enabled && operation.security().kinds().isEmpty() && publicOperationsStayPublic;
			if (isPublic) {
				publicOperations++;
			}
			String path = target.basePath() + operation.path();
			String key = path + "|" + enabled + "|" + isPublic;
			prototypes.computeIfAbsent(key, ignored -> new RouteEndpointRequestDto(path, List.of(), enabled,
					isPublic ? AuthMode.NONE : null, null));
			List<RouteMethod> methods = methodsByEndpoint.computeIfAbsent(key, ignored -> new ArrayList<>());
			if (!methods.contains(operation.method())) {
				methods.add(operation.method());
			}
		}
		List<RouteEndpointRequestDto> endpoints = new ArrayList<>();
		prototypes.forEach((key, prototype) -> endpoints.add(new RouteEndpointRequestDto(prototype.path(),
				methodsByEndpoint.get(key), prototype.enabled(), prototype.authMode(), null)));
		if (endpoints.isEmpty()) {
			throw ServicioException.badRequest(Constants.OPENAPI_NO_OPERATIONS_MESSAGE);
		}
		if (blocked > 0) {
			notes.add(blocked + " operation(s) need security the gateway cannot infer (JWT key or an unsupported "
					+ "scheme): their endpoints are created disabled. Configure the security and enable them");
		}
		notes.addAll(security.notes());
		if (publicOperations > 0) {
			notes.add(publicOperations + " operation(s) are public in the document: their endpoints are public "
					+ "(their own authentication is none), the rest of the route asks for the API key");
		}
		List<String> headers = headersOfAll(exposed, applyHeaders);
		if (applyHeaders) {
			Set<String> extra = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
			exposed.forEach(operation -> extra.addAll(operation.requiredHeaders()));
			headers.forEach(extra::remove);
			if (!extra.isEmpty()) {
				notes.add("Only the headers every operation requires are enforced; some operations also ask for "
						+ String.join(", ", extra));
			}
		}
		String joined = RouteEndpointUtils.joinPaths(prefix, endpoints);
		boolean anyEnabled = endpoints.stream().anyMatch(RouteEndpointRequestDto::enabled);
		String existing = existingRoutes.get(routeKey(joined, List.of()));
		if (existing != null) {
			return new OpenApiRouteItemDto(existing, joined, target.uri(), List.of(), stripPrefix, anyEnabled,
					security.authMode(), headers, OpenApiItemStatus.EXISTING,
					List.of("A route with these paths already exists: skipped"), prefix, endpoints);
		}
		for (RouteEndpointRequestDto endpoint : endpoints) {
			java.util.Optional<String> overlap = overlap(prefix + endpoint.path(), endpoint.methods(), existingRoutes);
			if (overlap.isPresent()) {
				notes.add(overlap.get());
				break;
			}
		}
		return new OpenApiRouteItemDto(uniqueName(baseName, takenNames), joined, target.uri(), List.of(), stripPrefix,
				anyEnabled, security.authMode(), headers, OpenApiItemStatus.NEW, notes, prefix, endpoints);
	}

	private static boolean needsManualSecurity(ParsedOperationDto operation) {
		return operation.security().kinds().contains(SecurityKind.JWT)
				|| operation.security().kinds().contains(SecurityKind.UNSUPPORTED);
	}

	/**
	 * Key that identifies a route by what it matches.
	 *
	 * @param path    the path predicate
	 * @param methods the accepted methods
	 * @return the key
	 */
	public static String routeKey(String path, List<RouteMethod> methods) {
		return path + " " + methods.stream().map(RouteMethod::name).sorted().toList();
	}

	/**
	 * Builds the item of a route: when a route with the same path and methods exists it is skipped and
	 * keeps its name; otherwise it is new and its name gets a number if the name is taken.
	 */
	private OpenApiRouteItemDto item(String baseName, Set<String> takenNames, String path, String uri,
			List<RouteMethod> methods, int stripPrefix, OpenApiSecurityDecisionDto security, List<String> headers,
			Map<String, String> existingRoutes) {
		String existing = existingRoutes.get(routeKey(path, methods));
		if (existing != null) {
			return new OpenApiRouteItemDto(existing, path, uri, methods, stripPrefix, security.enabled(),
					security.authMode(), headers, OpenApiItemStatus.EXISTING, List.of("A route with this path and "
							+ "methods already exists: skipped"));
		}
		List<String> notes = new ArrayList<>(security.notes());
		overlap(path, methods, existingRoutes).ifPresent(notes::add);
		return new OpenApiRouteItemDto(uniqueName(baseName, takenNames), path, uri, methods, stripPrefix,
				security.enabled(), security.authMode(), headers, OpenApiItemStatus.NEW, notes);
	}

	/**
	 * Looks for an existing route with a wildcard path ({@code /orders/**}) that also matches the new
	 * path: the gateway uses the first route that matches, so one of the two may never be reached.
	 */
	private java.util.Optional<String> overlap(String path, List<RouteMethod> methods,
			Map<String, String> existingRoutes) {
		for (Map.Entry<String, String> existing : existingRoutes.entrySet()) {
			int space = existing.getKey().indexOf(' ');
			String existingPath = existing.getKey().substring(0, space);
			String existingMethods = existing.getKey().substring(space + 1);
			// a route may list several patterns separated by commas
			boolean covers = java.util.Arrays.stream(existingPath.split(",")).anyMatch(pattern -> {
				String trimmed = pattern.trim();
				String base = trimmed.endsWith("/**") ? trimmed.substring(0, trimmed.length() - 3) : null;
				return base != null && (path.equals(base) || path.startsWith(base + "/"));
			});
			boolean sameMethods = "[]".equals(existingMethods) || methods.isEmpty()
					|| methods.stream().anyMatch(method -> existingMethods.contains(method.name()));
			if (covers && sameMethods) {
				return java.util.Optional.of("Overlaps the existing route '" + existing.getValue() + "' (" + existingPath
						+ "): the gateway uses the first route that matches");
			}
		}
		return java.util.Optional.empty();
	}

	private OpenApiSecurityDecisionDto securityOf(List<ParsedOperationDto> operations, boolean applySecurity, boolean wholeApi) {
		Set<SecurityKind> kinds = new LinkedHashSet<>();
		boolean anyPublic = false;
		for (ParsedOperationDto operation : operations) {
			kinds.addAll(operation.security().kinds());
			anyPublic |= operation.security().kinds().isEmpty();
		}
		List<String> notes = new ArrayList<>();
		if (kinds.contains(SecurityKind.JWT) || kinds.contains(SecurityKind.UNSUPPORTED)) {
			notes.add("Needs security the gateway cannot infer (JWT key or an unsupported scheme): created disabled. "
					+ "Configure its security and enable it");
			return new OpenApiSecurityDecisionDto(null, false, notes);
		}
		if (kinds.contains(SecurityKind.API_KEY)) {
			if (wholeApi && anyPublic) {
				notes.add("Some operations are public in the document; the whole route asks for the API key");
			}
			if (!applySecurity) {
				notes.add("The document asks for an API key but the security was not applied: the route is open");
				return new OpenApiSecurityDecisionDto(null, true, notes);
			}
			return new OpenApiSecurityDecisionDto(AuthMode.API_KEY, true, notes);
		}
		return new OpenApiSecurityDecisionDto(null, true, notes);
	}

	private List<String> headersOfAll(List<ParsedOperationDto> operations, boolean applyHeaders) {
		if (!applyHeaders) {
			return List.of();
		}
		List<String> common = null;
		for (ParsedOperationDto operation : operations) {
			if (common == null) {
				common = new ArrayList<>(operation.requiredHeaders());
			} else {
				Set<String> lower = new HashSet<>();
				operation.requiredHeaders().forEach(header -> lower.add(header.toLowerCase(Locale.ROOT)));
				common.removeIf(header -> !lower.contains(header.toLowerCase(Locale.ROOT)));
			}
		}
		return common == null ? List.of() : common;
	}

	private String normalizePrefix(String raw) {
		String prefix = raw == null ? "" : raw.trim();
		if (prefix.isEmpty() || "/".equals(prefix)) {
			return "";
		}
		if (!prefix.startsWith("/")) {
			prefix = "/" + prefix;
		}
		while (prefix.endsWith("/")) {
			prefix = prefix.substring(0, prefix.length() - 1);
		}
		if (!PREFIX.matcher(prefix).matches()) {
			throw ServicioException.badRequest(Constants.OPENAPI_PREFIX_INVALID_MESSAGE);
		}
		return prefix;
	}

	private OpenApiTargetDto target(String documentServer, String override) {
		String candidate = override != null && !override.isBlank() ? override.trim() : documentServer;
		if (candidate == null || candidate.isBlank()) {
			throw ServicioException.badRequest(Constants.OPENAPI_TARGET_REQUIRED_MESSAGE);
		}
		URI uri;
		try {
			uri = URI.create(candidate);
		} catch (IllegalArgumentException e) {
			throw ServicioException.badRequest(Constants.OPENAPI_TARGET_INVALID_MESSAGE);
		}
		if (uri.getScheme() == null) {
			throw ServicioException.badRequest(Constants.OPENAPI_TARGET_REQUIRED_MESSAGE);
		}
		boolean http = "http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme());
		if (!http || uri.getHost() == null) {
			throw ServicioException.badRequest(Constants.OPENAPI_TARGET_INVALID_MESSAGE);
		}
		String path = uri.getPath() == null ? "" : uri.getPath();
		while (path.endsWith("/")) {
			path = path.substring(0, path.length() - 1);
		}
		String origin = uri.getScheme().toLowerCase(Locale.ROOT) + "://" + uri.getRawAuthority();
		return new OpenApiTargetDto(origin, path);
	}

	private String operationSlug(ParsedOperationDto operation) {
		String id = operation.operationId() != null ? operation.operationId()
				: operation.method().name() + " " + operation.path();
		return slug(id);
	}

	private String uniqueName(String base, Set<String> taken) {
		String clean = truncate(base);
		if (!taken.contains(clean)) {
			return clean;
		}
		for (int i = 2;; i++) {
			String suffix = "-" + i;
			String candidate = truncate(base, MAX_NAME - suffix.length()) + suffix;
			if (!taken.contains(candidate)) {
				return candidate;
			}
		}
	}

	private static String truncate(String value) {
		return truncate(value, MAX_NAME);
	}

	private static String truncate(String value, int max) {
		return value.length() <= max ? value : value.substring(0, max);
	}

	/**
	 * Makes a name safe for a route: lower case letters, digits and dashes.
	 *
	 * @param text the text
	 * @return the slug, {@code api} when nothing is left
	 */
	static String slug(String text) {
		String slug = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
		return slug.isEmpty() ? "api" : slug;
	}
}
