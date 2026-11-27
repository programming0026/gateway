package com.juniverse.gateway.service;

import org.springframework.cloud.gateway.config.GlobalCorsProperties;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.BooleanSpec;
import org.springframework.cloud.gateway.route.builder.Buildable;
import org.springframework.cloud.gateway.route.builder.UriSpec;
import org.springframework.cloud.gateway.route.builder.PredicateSpec;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.cloud.gateway.route.builder.GatewayFilterSpec;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import com.juniverse.gateway.dto.EndpointPolicyDto;
import com.juniverse.gateway.model.Route;
import com.juniverse.gateway.model.RouteEndpoint;
import com.juniverse.gateway.util.Constants;
import com.juniverse.gateway.util.RouteOptionsUtils;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Instantiates a new api path route locator impl.
 *
 */
@AllArgsConstructor
@Slf4j
public class PathRouteLocatorImpl implements RouteLocator {

	/** Route metadata key read by the gateway to set the response timeout (milliseconds). */
	private static final String ROUTE_TIMEOUT_KEY = "response-timeout";

	/** Responses of the target that count as failures of the circuit breaker. */
	private static final Set<String> CIRCUIT_BREAKER_STATUSES = Set.of("500", "502", "503", "504");

	/** Route metadata key with the CORS policy. */
	private static final String CORS_METADATA_KEY = "cors";

	/** CORS headers that must appear once in the response. */
	private static final String CORS_HEADERS = "Access-Control-Allow-Origin Access-Control-Allow-Credentials Access-Control-Expose-Headers";

	/** Wait before the first retry. */
	private static final Duration RETRY_FIRST_BACKOFF = Duration.ofMillis(50);

	/** Longest wait between retries. */
	private static final Duration RETRY_MAX_BACKOFF = Duration.ofMillis(500);

	/** The api route service. */
	private final RouteService apiRouteService;

	/** The route locator builder. */
	private final RouteLocatorBuilder routeLocatorBuilder;

	/** The CORS policies of the routes. */
	private final CorsPolicyService corsPolicyService;

	/** The endpoints of the routes. */
	private final RouteEndpointService routeEndpointService;

	/** The global CORS configurations of the gateway, where the patterns after the first one of a route are added. */
	private final GlobalCorsProperties globalCorsProperties;

	/** The patterns this locator added to the global CORS configurations (to remove them on the next build). */
	private final Set<String> extraCorsPatterns = java.util.concurrent.ConcurrentHashMap.newKeySet();

	/**
	 * Gets the routes.
	 *
	 * @return the routes
	 */
	@Override
	public Flux<org.springframework.cloud.gateway.route.Route> getRoutes() {
		RouteLocatorBuilder.Builder routesBuilder = routeLocatorBuilder.routes();
		return Mono.zip(corsPolicyService.findAll(), routeEndpointService.findAll())
				.flatMapMany(tuple -> apiRouteService.findApiRoutes().filter(RouteOptionsUtils::isEnabled)
						.doOnSubscribe(subscription -> clearExtraCorsPatterns())
						.doOnNext(apiRoute -> addRoute(routesBuilder, apiRoute, tuple.getT1(),
								tuple.getT2().get(apiRoute.getName())))
						.then(Mono.fromSupplier(() -> routesBuilder.build())).flatMapMany(RouteLocator::getRoutes));
	}

	/**
	 * Adds the gateway routes of a route. A route with endpoints becomes one gateway route per enabled
	 * endpoint, all with the name of the route (so every rule, limit and policy keyed by the name applies
	 * to all of them); a route without endpoints uses its own path and methods.
	 *
	 * @param routesBuilder the builder
	 * @param apiRoute      the route
	 * @param policies      the CORS policies by route name
	 * @param endpoints     the endpoints of the route, or null when it has none
	 */
	private void addRoute(RouteLocatorBuilder.Builder routesBuilder, Route apiRoute,
			Map<String, Map<String, Object>> policies, List<RouteEndpoint> endpoints) {
		if (endpoints == null) {
			registerExtraCorsPatterns(apiRoute, policies);
			routesBuilder.route(apiRoute.getName(),
					spec -> setPredicateSpec(apiRoute, spec, policies, apiRoute.getPath(), apiRoute.getMethods(), null));
			return;
		}
		for (RouteEndpoint endpoint : endpoints) {
			if (RouteOptionsUtils.isEnabled(endpoint)) {
				routesBuilder.route(apiRoute.getName(), spec -> setPredicateSpec(apiRoute, spec, policies,
						RouteOptionsUtils.endpointPath(apiRoute, endpoint), endpoint.getMethods(),
						RouteOptionsUtils.endpointPolicy(endpoint).orElse(null)));
			}
		}
	}

	/**
	 * Sets the predicate spec.
	 *
	 * @param apiRoute      the api route
	 * @param predicateSpec the predicate spec
	 * @param corsPolicies  the CORS policies by route name
	 * @param path          the path of the gateway route: the path of the route, or prefix + path of an endpoint
	 * @param methodsText   the accepted methods, comma separated
	 * @param endpointPolicy what the endpoint decides for itself, or null
	 * @return the buildable
	 */
	private Buildable<org.springframework.cloud.gateway.route.Route> setPredicateSpec(Route apiRoute, PredicateSpec predicateSpec,
			Map<String, Map<String, Object>> corsPolicies, String path, String methodsText,
			EndpointPolicyDto endpointPolicy) {
		HttpMethod[] methods = RouteOptionsUtils.parseMethods(methodsText);
		int stripPrefix = RouteOptionsUtils.stripPrefix(apiRoute);
		String targetPrefix = RouteOptionsUtils.targetPrefix(apiRoute);
		int timeout = RouteOptionsUtils.responseTimeoutMs(apiRoute);
		log.debug("Name: {} - Path: {} - Uri: {} - Methods: {} - StripPrefix: {} - TargetPrefix: {} - Timeout: {}",
				apiRoute.getName(), path, apiRoute.getUri(), methods, stripPrefix, targetPrefix, timeout);
		BooleanSpec predicate = predicateSpec.path(RouteOptionsUtils.parsePaths(path));
		if (methods.length > 0) {
			// OPTIONS always matches so a CORS preflight reaches the gateway filter, which answers it or
			// rejects it with 404 when the route does not accept OPTIONS (see ALLOWED_METHODS_METADATA)
			HttpMethod[] matching = Arrays.asList(methods).contains(HttpMethod.OPTIONS) ? methods
					: Stream.concat(Arrays.stream(methods), Stream.of(HttpMethod.OPTIONS)).toArray(HttpMethod[]::new);
			predicate = predicate.and().method(matching);
		}
		int retries = RouteOptionsUtils.retries(apiRoute);
		boolean circuitBreaker = RouteOptionsUtils.isCircuitBreakerEnabled(apiRoute);
		UriSpec filtered = predicate.filters(f -> applyFilters(f, apiRoute.getName(), stripPrefix, targetPrefix, retries, circuitBreaker));
		if (timeout > 0) {
			filtered = filtered.metadata(ROUTE_TIMEOUT_KEY, timeout);
		}
		if (endpointPolicy != null) {
			// What the endpoint decides for itself (authentication, limits, quotas) is read by the gateway filter
			filtered = filtered.metadata(Constants.ENDPOINT_POLICY_METADATA, endpointPolicy);
		}
		if (methods.length > 0) {
			filtered = filtered.metadata(Constants.ALLOWED_METHODS_METADATA,
					Arrays.stream(methods).map(HttpMethod::name).collect(Collectors.joining(",")));
		}
		// Spring Cloud Gateway reads the CORS policy of a route from its "cors" metadata: the rule of the
		// route, otherwise the rule for every route
		Map<String, Object> cors = corsPolicies.getOrDefault(apiRoute.getName(),
				corsPolicies.get(Constants.GLOBAL_SCOPE));
		if (cors != null) {
			filtered = filtered.metadata(CORS_METADATA_KEY, cors);
		}
		return filtered.uri(apiRoute.getUri());
	}

	/**
	 * Spring Cloud Gateway registers the CORS policy of a route under the first pattern of its path only.
	 * The other patterns of the route are registered here, in the global configurations, so the whole
	 * route has the same policy.
	 *
	 * @param apiRoute the route
	 * @param policies the CORS policies by route name
	 */
	private void registerExtraCorsPatterns(Route apiRoute, Map<String, Map<String, Object>> policies) {
		String[] patterns = RouteOptionsUtils.parsePaths(apiRoute.getPath());
		Map<String, Object> policy = policies.getOrDefault(apiRoute.getName(), policies.get(Constants.GLOBAL_SCOPE));
		if (policy == null || patterns.length < 2) {
			return;
		}
		for (int i = 1; i < patterns.length; i++) {
			globalCorsProperties.getCorsConfigurations().putIfAbsent(patterns[i],
					CorsPolicyServiceImpl.toConfiguration(policy));
			extraCorsPatterns.add(patterns[i]);
		}
	}

	private void clearExtraCorsPatterns() {
		extraCorsPatterns.forEach(globalCorsProperties.getCorsConfigurations()::remove);
		extraCorsPatterns.clear();
	}

	/**
	 * Adds the filters of a route. The order matters: the first one is the outermost, so the circuit
	 * breaker sees the final result after the retries, and a retried request counts as one call.
	 *
	 * @param spec           the filter spec
	 * @param routeName      the route name (name of the circuit breaker)
	 * @param stripPrefix    path segments to remove
	 * @param targetPrefix   path to add in front of what is forwarded (empty = none)
	 * @param retries        retries of a failed idempotent request
	 * @param circuitBreaker whether to protect the target with a circuit breaker
	 * @return the spec
	 */
	private GatewayFilterSpec applyFilters(GatewayFilterSpec spec, String routeName, int stripPrefix, String targetPrefix,
			int retries, boolean circuitBreaker) {
		// The CORS headers set by the gateway win over the ones the target may send
		spec = spec.dedupeResponseHeader(CORS_HEADERS, "RETAIN_FIRST");
		if (circuitBreaker) {
			spec = spec.circuitBreaker(config -> config.setName(routeName).setStatusCodes(CIRCUIT_BREAKER_STATUSES));
		}
		if (stripPrefix > 0) {
			spec = spec.stripPrefix(stripPrefix);
		}
		if (!targetPrefix.isEmpty()) {
			// After the strip: /jsonmock/countries -> /countries -> /api/countries
			spec = spec.prefixPath(targetPrefix);
		}
		if (retries > 0) {
			spec = spec.retry(config -> {
				config.setRetries(retries);
				config.setMethods(HttpMethod.GET, HttpMethod.HEAD, HttpMethod.OPTIONS);
				config.setStatuses(HttpStatus.BAD_GATEWAY, HttpStatus.SERVICE_UNAVAILABLE, HttpStatus.GATEWAY_TIMEOUT);
				config.setBackoff(RETRY_FIRST_BACKOFF, RETRY_MAX_BACKOFF, 2);
			});
		}
		return spec;
	}
}
