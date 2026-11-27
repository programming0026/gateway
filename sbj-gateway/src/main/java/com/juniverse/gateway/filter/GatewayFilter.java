package com.juniverse.gateway.filter;

import java.util.Optional;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import com.juniverse.gateway.dto.RateLimitResultDto;
import com.juniverse.gateway.exception.ServicioException;
import com.juniverse.gateway.dto.EndpointPolicyDto;
import com.juniverse.gateway.dto.QuotaResultDto;
import com.juniverse.gateway.dto.RateLimitResultDto;
import com.juniverse.gateway.dto.RequestSummaryDto;
import com.juniverse.gateway.enums.RejectionReason;
import com.juniverse.gateway.service.GatewayObservabilityService;
import com.juniverse.gateway.service.QuotaService;
import com.juniverse.gateway.util.CorrelationIdUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import java.util.Arrays;
import com.juniverse.gateway.service.AuthenticationService;
import com.juniverse.gateway.service.ClientIpResolver;
import com.juniverse.gateway.service.HeaderValidationService;
import com.juniverse.gateway.service.IpRangeService;
import com.juniverse.gateway.service.RateLimiterService;
import com.juniverse.gateway.util.Constants;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * The Class GatewayFilter. Global filter that, before routing a request,
 * applies in this order:
 * <ol>
 * <li>IP rules (CIDR allow/deny, global and of the matched route; a single
 * blocked IP is just a {@code DENY} rule): 403 if the IP is denied or outside
 * the allowed ranges, 503 if the rules cannot be loaded (fail closed);</li>
 * <li>rate limit of the matched route: 429 if exceeded (fail open if Redis
 * fails);</li>
 * <li>mandatory headers (global and of the matched route): 400 if one is
 * missing or invalid, 503 if the rules cannot be loaded (fail closed);</li>
 * <li>authentication required by the matched route (none, API key or JWT):
 * 401 if the credentials are missing or invalid;</li>
 * <li>the identity rate limit of the matched route (per API key or JWT subject, only when the
 * route has one): 429 if exceeded.</li>
 * </ol>
 * The cheap IP checks and the rate limit run first so that abusive clients are
 * rejected before any credential or header is processed. The filter only
 * orchestrates; each rule lives in its own service. It also gives every request a correlation id
 * ({@code X-Correlation-Id}, the client's when it is safe), writes the access log line and counts the
 * rejections per policy. CORS is not handled here: Spring answers the preflight requests before any filter,
 * from the {@code cors} metadata of the matched route (see {@code PathRouteLocatorImpl}).
 *
 * @author Java Universe
 */
@Component
@AllArgsConstructor
@Slf4j
public class GatewayFilter implements GlobalFilter, Ordered {

    /** The client IP resolver. */
    private final ClientIpResolver clientIpResolver;

    /** The IP range service. */
    private final IpRangeService ipRangeService;

    /** The rate limiter service. */
    private final RateLimiterService rateLimiterService;

    /** The header validation service. */
    private final HeaderValidationService headerValidationService;

    /** The authentication service. */
    private final AuthenticationService authenticationService;

    /** The access log and metrics. */
    private final GatewayObservabilityService observability;

    /** The daily and monthly quotas. */
    private final QuotaService quotaService;

    /**
     * Filter.
     *
     * @param exchange the exchange
     * @param chain the chain
     * @return the mono
     */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        Optional<String> clientIp = clientIpResolver.resolve(exchange);
        String ipAddress = clientIp.orElse(null);
        String routeName = route == null ? null : route.getId();
        String received = exchange.getRequest().getHeaders().getFirst(Constants.CORRELATION_ID_HEADER);
        String correlationId = CorrelationIdUtils.resolve(received);
        observe(exchange, routeName, ipAddress, correlationId);
        if (ipAddress == null) {
            log.warn("Client IP address could not be resolved for path {}; skipping the rate limit",
                    exchange.getRequest().getPath());
        }

        return counted(checkIpRanges(exchange, route, ipAddress), routeName, RejectionReason.IP_RULES)
                .then(Mono.defer(() -> ipAddress == null ? Mono.<Void>empty()
                        : counted(applyRateLimit(exchange, route, ipAddress), routeName,
                                RejectionReason.RATE_LIMIT)))
                .then(Mono.defer(() -> rejectUnlistedOptions(exchange, route)))
                .then(Mono.defer(() -> counted(validateHeaders(exchange, route), routeName,
                        RejectionReason.HEADERS)))
                .then(Mono.defer(() -> counted(authenticate(exchange, route), routeName,
                        RejectionReason.AUTHENTICATION)))
                .then(Mono.defer(() -> counted(applyIdentityRateLimit(exchange, route), routeName,
                        RejectionReason.IDENTITY_RATE_LIMIT)))
                .then(Mono.defer(() -> counted(applyQuota(exchange, route), routeName, RejectionReason.QUOTA)))
                .then(Mono.defer(() -> chain.filter(withCorrelationId(exchange, received, correlationId))));
    }

    /**
     * Rejects an OPTIONS request on a route restricted to other methods. Such routes also match OPTIONS
     * (so Spring can find the route and answer a CORS preflight with its CORS policy); an OPTIONS request
     * that reaches this filter is not a preflight Spring answered, so it must behave as before: the route
     * does not accept it.
     *
     * @param exchange the exchange
     * @param route the matched route (may be null)
     * @return an empty Mono if the request may continue
     */
    private Mono<Void> rejectUnlistedOptions(ServerWebExchange exchange, Route route) {
        if (route == null || !HttpMethod.OPTIONS.equals(exchange.getRequest().getMethod())) {
            return Mono.empty();
        }
        Object allowed = route.getMetadata().get(Constants.ALLOWED_METHODS_METADATA);
        if (allowed instanceof String methods && !Arrays.asList(methods.split(",")).contains("OPTIONS")) {
            return Mono.error(new ServicioException(Constants.METHOD_NOT_ALLOWED_MESSAGE, HttpStatus.NOT_FOUND));
        }
        return Mono.empty();
    }

    /**
     * Counts the requests that a policy step rejects.
     *
     * @param step the policy step
     * @param routeName the matched route name (may be null)
     * @param reason the policy
     * @return the same step
     */
    private Mono<Void> counted(Mono<Void> step, String routeName, RejectionReason reason) {
        return step.doOnError(ServicioException.class, error -> observability.rejected(routeName, reason));
    }

    /**
     * Sets the correlation id in the response and writes the access log line just before the response
     * is committed (the status is known by then, also for the requests rejected by a policy).
     *
     * @param exchange the exchange
     * @param routeName the matched route name (may be null)
     * @param ipAddress the client IP address (may be null)
     * @param correlationId the correlation id
     */
    private void observe(ServerWebExchange exchange, String routeName, String ipAddress, String correlationId) {
        long start = System.nanoTime();
        exchange.getResponse().getHeaders().set(Constants.CORRELATION_ID_HEADER, correlationId);
        exchange.getResponse().beforeCommit(() -> {
            HttpStatusCode status = exchange.getResponse().getStatusCode();
            String identity = exchange.getAttribute(Constants.IDENTITY_ATTRIBUTE);
            observability.completed(new RequestSummaryDto(exchange.getRequest().getMethod().name(),
                    exchange.getRequest().getPath().value(), routeName == null ? Constants.NO_VALUE : routeName,
                    status == null ? 0 : status.value(), System.nanoTime() - start,
                    ipAddress == null ? Constants.NO_VALUE : ipAddress,
                    identity == null ? Constants.NO_VALUE : identity, correlationId));
            return Mono.empty();
        });
    }

    /**
     * Makes the target service receive the correlation id (the one of the client or the generated one).
     *
     * @param exchange the exchange
     * @param received the header value the client sent (may be null)
     * @param correlationId the correlation id
     * @return the exchange to continue with
     */
    private ServerWebExchange withCorrelationId(ServerWebExchange exchange, String received, String correlationId) {
        if (correlationId.equals(received)) {
            return exchange;
        }
        return exchange.mutate()
                .request(request -> request.headers(headers -> headers.set(Constants.CORRELATION_ID_HEADER,
                        correlationId)))
                .build();
    }

    /**
     * Rejects the request if the IP address is denied or outside the allowed ranges.
     *
     * @param exchange the exchange
     * @param route the matched route (may be null)
     * @param ipAddress the client IP address (may be null)
     * @return an empty Mono if the IP is allowed
     */
    private Mono<Void> checkIpRanges(ServerWebExchange exchange, Route route, String ipAddress) {
        String routeName = route == null ? null : route.getId();
        return ipRangeService.isAllowed(routeName, ipAddress)
                .onErrorMap(error -> {
                    log.error("Error evaluating the IP rules for IP address {}", ipAddress, error);
                    return new ServicioException(Constants.IP_VALIDATION_ERROR_MESSAGE,
                            HttpStatus.SERVICE_UNAVAILABLE, error);
                })
                .flatMap(allowed -> {
                    if (!Boolean.TRUE.equals(allowed)) {
                        log.warn("Request from IP address {} to path {} rejected by the IP rules", ipAddress,
                                exchange.getRequest().getPath());
                        return Mono.<Void>error(
                                new ServicioException(Constants.IP_NOT_ALLOWED_MESSAGE, HttpStatus.FORBIDDEN));
                    }
                    return Mono.<Void>empty();
                });
    }

    /**
     * Applies the rate limit of the matched route to the client.
     *
     * @param exchange the exchange
     * @param route the matched route (may be null)
     * @param ipAddress the client IP address
     * @return an empty Mono if the request is within the limit
     */
    private Mono<Void> applyRateLimit(ServerWebExchange exchange, Route route, String ipAddress) {
        if (route == null) {
            return Mono.empty();
        }
        EndpointPolicyDto policy = endpointPolicy(route);
        // An endpoint with its own limit uses its own bucket instead of the one of the route
        Mono<RateLimitResultDto> consumed = policy != null && policy.client() != null
                ? rateLimiterService.consume(scopeOf(route, policy), ipAddress, policy.client())
                : rateLimiterService.consume(route.getId(), ipAddress);
        return consumed
                .flatMap(result -> {
                    addRateLimitHeaders(exchange, result);
                    if (!result.allowed()) {
                        log.warn("Rate limit exceeded for IP address {} on route {}", ipAddress, route.getId());
                        return Mono.<Void>error(new ServicioException(Constants.RATE_LIMIT_EXCEEDED_MESSAGE,
                                HttpStatus.TOO_MANY_REQUESTS));
                    }
                    return Mono.<Void>empty();
                });
    }

    /**
     * Validates the mandatory headers of the matched route.
     *
     * @param exchange the exchange
     * @param route the matched route (may be null)
     * @return an empty Mono if the request carries the required headers
     */
    private Mono<Void> validateHeaders(ServerWebExchange exchange, Route route) {
        if (route == null) {
            return Mono.empty();
        }
        return headerValidationService.validate(exchange, route.getId());
    }

    /**
     * Authenticates the request according to the matched route.
     *
     * @param exchange the exchange
     * @param route the matched route (may be null)
     * @return an empty Mono if the request is authenticated or needs no authentication
     */
    private Mono<Void> authenticate(ServerWebExchange exchange, Route route) {
        if (route == null) {
            return Mono.empty();
        }
        EndpointPolicyDto policy = endpointPolicy(route);
        return policy != null && policy.authMode() != null
                ? authenticationService.authenticate(exchange, route.getId(), policy.authMode())
                : authenticationService.authenticate(exchange, route.getId());
    }

    /**
     * What the matched endpoint decides for itself, if anything.
     *
     * @param route the matched route (may be null)
     * @return the policy, or null when the endpoint uses the one of its route
     */
    private EndpointPolicyDto endpointPolicy(Route route) {
        return route != null && route.getMetadata().get(Constants.ENDPOINT_POLICY_METADATA) instanceof EndpointPolicyDto policy
                ? policy
                : null;
    }

    /**
     * Where the buckets of an endpoint with its own limits live: the route and the endpoint.
     *
     * @param route the matched route
     * @param policy the policy of the endpoint
     * @return the scope
     */
    private String scopeOf(Route route, EndpointPolicyDto policy) {
        return route.getId() + "/" + policy.key();
    }

    /**
     * Applies the identity limit of the matched route to the authenticated caller (API key or JWT
     * subject), so callers behind the same IP (NAT, proxy) do not share a bucket. It does nothing
     * when the request was not authenticated or the route has no identity limit.
     *
     * @param exchange the exchange
     * @param route the matched route (may be null)
     * @return an empty Mono if the request is within the limit
     */
    private Mono<Void> applyIdentityRateLimit(ServerWebExchange exchange, Route route) {
        String identity = exchange.getAttribute(Constants.IDENTITY_ATTRIBUTE);
        if (route == null || identity == null) {
            return Mono.empty();
        }
        EndpointPolicyDto policy = endpointPolicy(route);
        Mono<RateLimitResultDto> consumed = policy != null && policy.identity() != null
                ? rateLimiterService.consumeIdentity(scopeOf(route, policy), identity, policy.identity())
                : rateLimiterService.consumeIdentity(route.getId(), identity);
        return consumed
                .flatMap(result -> {
                    if (!result.allowed()) {
                        log.warn("Identity rate limit exceeded for {} on route {}", identity, route.getId());
                        return Mono.<Void>error(new ServicioException(Constants.RATE_LIMIT_EXCEEDED_MESSAGE,
                                HttpStatus.TOO_MANY_REQUESTS));
                    }
                    return Mono.<Void>empty();
                });
    }

    /**
     * Applies the daily and monthly quota of the matched route to the authenticated caller. It does
     * nothing when the request was not authenticated or the route has no quota. The remaining requests
     * are reported in {@code X-Quota-Daily-Remaining} and {@code X-Quota-Monthly-Remaining}; when a
     * quota is used up the answer is 429 with {@code Retry-After}.
     *
     * @param exchange the exchange
     * @param route the matched route (may be null)
     * @return an empty Mono if the request is within the quota
     */
    private Mono<Void> applyQuota(ServerWebExchange exchange, Route route) {
        String identity = exchange.getAttribute(Constants.IDENTITY_ATTRIBUTE);
        if (route == null || identity == null) {
            return Mono.empty();
        }
        EndpointPolicyDto policy = endpointPolicy(route);
        Mono<QuotaResultDto> consumed = policy != null && policy.quota() != null
                ? quotaService.consume(scopeOf(route, policy), identity, policy.quota())
                : quotaService.consume(route.getId(), identity);
        return consumed
                .flatMap(result -> {
                    HttpHeaders headers = exchange.getResponse().getHeaders();
                    if (result.remainingDaily() >= 0) {
                        headers.set(Constants.QUOTA_DAILY_REMAINING_HEADER, String.valueOf(result.remainingDaily()));
                    }
                    if (result.remainingMonthly() >= 0) {
                        headers.set(Constants.QUOTA_MONTHLY_REMAINING_HEADER,
                                String.valueOf(result.remainingMonthly()));
                    }
                    if (!result.allowed()) {
                        log.warn("Quota used up for {} on route {}", identity, route.getId());
                        headers.set(HttpHeaders.RETRY_AFTER, String.valueOf(result.retryAfterSeconds()));
                        return Mono.<Void>error(new ServicioException(Constants.QUOTA_EXCEEDED_MESSAGE,
                                HttpStatus.TOO_MANY_REQUESTS));
                    }
                    return Mono.<Void>empty();
                });
    }

    /**
     * Adds the rate limit information to the response headers.
     *
     * @param exchange the exchange
     * @param result the rate limit result
     */
    private void addRateLimitHeaders(ServerWebExchange exchange, RateLimitResultDto result) {
        exchange.getResponse().getHeaders().set(Constants.RATE_LIMIT_REMAINING_HEADER,
                String.valueOf(result.remainingTokens()));
        exchange.getResponse().getHeaders().set(Constants.RATE_LIMIT_REPLENISH_RATE_HEADER,
                String.valueOf(result.config().replenishRate()));
        exchange.getResponse().getHeaders().set(Constants.RATE_LIMIT_BURST_CAPACITY_HEADER,
                String.valueOf(result.config().burstCapacity()));
    }

    /**
     * Gets the order.
     *
     * @return the order
     */
    @Override
    public int getOrder() {
        return Constants.IP_FILTER_ORDER;
    }

}
