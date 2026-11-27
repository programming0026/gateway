package com.juniverse.gateway.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import com.juniverse.gateway.dto.RateLimitConfigDto;
import com.juniverse.gateway.dto.RateLimitResultDto;
import com.juniverse.gateway.exception.ServicioException;
import com.juniverse.gateway.service.AuthenticationService;
import com.juniverse.gateway.service.ClientIpResolver;
import com.juniverse.gateway.service.HeaderValidationService;
import com.juniverse.gateway.service.IpRangeService;
import com.juniverse.gateway.service.RateLimiterService;
import com.juniverse.gateway.util.Constants;

import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * Unit tests for {@link GatewayFilter}.
 */
public class GatewayFilterTest {

	private static final String IP = "10.0.0.1";

	private static final String ROUTE = "project-a";

	private ClientIpResolver clientIpResolver;

	private IpRangeService ipRangeService;

	private RateLimiterService rateLimiterService;

	private HeaderValidationService headerValidationService;

	private AuthenticationService authenticationService;

	private com.juniverse.gateway.service.GatewayObservabilityService observability;

	private com.juniverse.gateway.service.QuotaService quotaService;

	private GatewayFilterChain chain;

	private GatewayFilter filter;

	private MockServerWebExchange exchange;

	@BeforeEach
	public void setUp() throws Exception {
		clientIpResolver = mock(ClientIpResolver.class);
		ipRangeService = mock(IpRangeService.class);
		rateLimiterService = mock(RateLimiterService.class);
		headerValidationService = mock(HeaderValidationService.class);
		authenticationService = mock(AuthenticationService.class);
		observability = mock(com.juniverse.gateway.service.GatewayObservabilityService.class);
		quotaService = mock(com.juniverse.gateway.service.QuotaService.class);
		when(quotaService.consume(any(), any())).thenReturn(Mono.empty());
		chain = mock(GatewayFilterChain.class);

		when(ipRangeService.isAllowed(any(), any())).thenReturn(Mono.just(true));
		when(headerValidationService.validate(any(), any())).thenReturn(Mono.empty());
		when(authenticationService.authenticate(any(), any())).thenReturn(Mono.empty());
		when(chain.filter(any())).thenReturn(Mono.empty());

		filter = new GatewayFilter(clientIpResolver, ipRangeService, rateLimiterService, headerValidationService,
				authenticationService, observability, quotaService);
		exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/test")
				.remoteAddress(new InetSocketAddress(InetAddress.getByName(IP), 1234)));
		when(clientIpResolver.resolve(exchange)).thenReturn(Optional.of(IP));
	}

	private void matchRoute() {
		Route route = Route.async().id(ROUTE).uri("http://localhost").predicate(e -> true).build();
		exchange.getAttributes().put(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR, route);
	}

	private RateLimitResultDto result(boolean allowed, long remaining) {
		return new RateLimitResultDto(allowed, remaining, new RateLimitConfigDto(5, 10));
	}

	private void allowRateLimit() {
		when(rateLimiterService.consume(ROUTE, IP)).thenReturn(Mono.just(result(true, 9)));
	}

	private void assertRejected(HttpStatus status, String message) {
		StepVerifier.create(filter.filter(exchange, chain)).expectErrorSatisfies(error -> {
			ServicioException ex = (ServicioException) error;
			assertEquals(status, ex.getStatus());
			assertEquals(message, ex.getMessage());
		}).verify();
		verify(chain, never()).filter(any());
	}

	@Test
	public void allowsRequestWhenNoRouteMatched() {
		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

		verify(chain).filter(any());
		verify(rateLimiterService, never()).consume(any(), any());
		verify(headerValidationService, never()).validate(any(), any());
		verify(authenticationService, never()).authenticate(any(), any());
	}

	@Test
	public void rejectsRequestWhenIpRulesDenyIt() {
		matchRoute();
		when(ipRangeService.isAllowed(ROUTE, IP)).thenReturn(Mono.just(false));

		assertRejected(HttpStatus.FORBIDDEN, Constants.IP_NOT_ALLOWED_MESSAGE);

		verify(rateLimiterService, never()).consume(any(), any());
		verify(headerValidationService, never()).validate(any(), any());
		verify(authenticationService, never()).authenticate(any(), any());
	}

	@Test
	public void failsClosedWhenIpRulesCannotBeLoaded() {
		matchRoute();
		when(ipRangeService.isAllowed(ROUTE, IP)).thenReturn(Mono.error(new IllegalStateException("db down")));

		assertRejected(HttpStatus.SERVICE_UNAVAILABLE, Constants.IP_VALIDATION_ERROR_MESSAGE);
	}

	@Test
	public void appliesIpRulesEvenWhenIpCannotBeResolved() {
		matchRoute();
		when(clientIpResolver.resolve(exchange)).thenReturn(Optional.empty());
		when(ipRangeService.isAllowed(ROUTE, null)).thenReturn(Mono.just(false));

		assertRejected(HttpStatus.FORBIDDEN, Constants.IP_NOT_ALLOWED_MESSAGE);
	}

	@Test
	public void skipsOnlyTheRateLimitWhenIpCannotBeResolved() {
		matchRoute();
		when(clientIpResolver.resolve(exchange)).thenReturn(Optional.empty());

		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

		verify(rateLimiterService, never()).consume(any(), any());
		verify(headerValidationService).validate(exchange, ROUTE);
		verify(authenticationService).authenticate(exchange, ROUTE);
		verify(chain).filter(any());
	}

	@Test
	public void allowsRequestWithinRateLimitAndAddsHeaders() {
		matchRoute();
		allowRateLimit();

		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

		verify(chain).filter(any());
		assertEquals("9", exchange.getResponse().getHeaders().getFirst(Constants.RATE_LIMIT_REMAINING_HEADER));
		assertEquals("5", exchange.getResponse().getHeaders().getFirst(Constants.RATE_LIMIT_REPLENISH_RATE_HEADER));
		assertEquals("10", exchange.getResponse().getHeaders().getFirst(Constants.RATE_LIMIT_BURST_CAPACITY_HEADER));
	}

	@Test
	public void rejectsRequestWhenRateLimitIsExceeded() {
		matchRoute();
		when(rateLimiterService.consume(ROUTE, IP)).thenReturn(Mono.just(result(false, 0)));

		assertRejected(HttpStatus.TOO_MANY_REQUESTS, Constants.RATE_LIMIT_EXCEEDED_MESSAGE);

		assertEquals("0", exchange.getResponse().getHeaders().getFirst(Constants.RATE_LIMIT_REMAINING_HEADER));
		verify(headerValidationService, never()).validate(any(), any());
		verify(authenticationService, never()).authenticate(any(), any());
	}

	@Test
	public void rejectsRequestWhenRequiredHeadersAreMissing() {
		matchRoute();
		allowRateLimit();
		when(headerValidationService.validate(exchange, ROUTE)).thenReturn(
				Mono.error(new ServicioException("Missing required header: X-Tenant-Id", HttpStatus.BAD_REQUEST)));

		assertRejected(HttpStatus.BAD_REQUEST, "Missing required header: X-Tenant-Id");

		verify(authenticationService, never()).authenticate(any(), any());
	}

	@Test
	public void authenticatesTheMatchedRouteAfterTheOtherRules() {
		matchRoute();
		allowRateLimit();

		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

		verify(authenticationService).authenticate(exchange, ROUTE);
		verify(chain).filter(any());
	}

	@Test
	public void rejectsRequestWhenAuthenticationFails() {
		matchRoute();
		allowRateLimit();
		when(authenticationService.authenticate(exchange, ROUTE)).thenReturn(
				Mono.error(new ServicioException(Constants.AUTHENTICATION_REQUIRED_MESSAGE, HttpStatus.UNAUTHORIZED)));

		assertRejected(HttpStatus.UNAUTHORIZED, Constants.AUTHENTICATION_REQUIRED_MESSAGE);
	}


	@Test
	public void appliesTheIdentityLimitOfAnAuthenticatedCaller() {
		matchRoute();
		allowRateLimit();
		when(authenticationService.authenticate(any(), any())).thenAnswer(invocation -> {
			exchange.getAttributes().put(Constants.IDENTITY_ATTRIBUTE, "key:abc");
			return Mono.empty();
		});
		when(rateLimiterService.consumeIdentity(ROUTE, "key:abc")).thenReturn(Mono.just(result(true, 4)));

		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

		verify(rateLimiterService).consumeIdentity(ROUTE, "key:abc");
		verify(chain).filter(any());
	}

	@Test
	public void rejectsACallerThatExceededItsIdentityLimit() {
		matchRoute();
		allowRateLimit();
		when(authenticationService.authenticate(any(), any())).thenAnswer(invocation -> {
			exchange.getAttributes().put(Constants.IDENTITY_ATTRIBUTE, "jwt:billing");
			return Mono.empty();
		});
		when(rateLimiterService.consumeIdentity(ROUTE, "jwt:billing")).thenReturn(Mono.just(result(false, 0)));

		assertRejected(HttpStatus.TOO_MANY_REQUESTS, Constants.RATE_LIMIT_EXCEEDED_MESSAGE);
	}

	@Test
	public void passesWhenTheRouteHasNoIdentityLimit() {
		matchRoute();
		allowRateLimit();
		when(authenticationService.authenticate(any(), any())).thenAnswer(invocation -> {
			exchange.getAttributes().put(Constants.IDENTITY_ATTRIBUTE, "key:abc");
			return Mono.empty();
		});
		when(rateLimiterService.consumeIdentity(ROUTE, "key:abc")).thenReturn(Mono.empty());

		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

		verify(chain).filter(any());
	}

	@Test
	public void doesNotApplyTheIdentityLimitWithoutAnIdentity() {
		matchRoute();
		allowRateLimit();

		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

		verify(rateLimiterService, never()).consumeIdentity(any(), any());
	}

	@Test
	public void generatesACorrelationIdForTheResponseAndTheTarget() {
		matchRoute();
		allowRateLimit();
		org.mockito.ArgumentCaptor<org.springframework.web.server.ServerWebExchange> forwarded =
				org.mockito.ArgumentCaptor.forClass(org.springframework.web.server.ServerWebExchange.class);

		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

		String id = exchange.getResponse().getHeaders().getFirst(Constants.CORRELATION_ID_HEADER);
		assertTrue(id != null && !id.isBlank());
		verify(chain).filter(forwarded.capture());
		assertEquals(id, forwarded.getValue().getRequest().getHeaders().getFirst(Constants.CORRELATION_ID_HEADER));
	}

	@Test
	public void keepsAValidCorrelationIdOfTheClientAndReplacesAnUnsafeOne() throws Exception {
		matchRoute();
		allowRateLimit();
		exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/test")
				.header(Constants.CORRELATION_ID_HEADER, "abc-123")
				.remoteAddress(new InetSocketAddress(InetAddress.getByName(IP), 1234)));
		when(clientIpResolver.resolve(exchange)).thenReturn(Optional.of(IP));
		matchRoute();

		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();
		assertEquals("abc-123", exchange.getResponse().getHeaders().getFirst(Constants.CORRELATION_ID_HEADER));

		exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/test")
				.header(Constants.CORRELATION_ID_HEADER, "bad value\r\nX: y")
				.remoteAddress(new InetSocketAddress(InetAddress.getByName(IP), 1234)));
		when(clientIpResolver.resolve(exchange)).thenReturn(Optional.of(IP));
		matchRoute();

		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();
		String replaced = exchange.getResponse().getHeaders().getFirst(Constants.CORRELATION_ID_HEADER);
		assertTrue(replaced.matches("[0-9a-f-]{36}"));
	}

	@Test
	public void countsTheRequestsRejectedByEachPolicy() {
		matchRoute();
		when(ipRangeService.isAllowed(ROUTE, IP)).thenReturn(Mono.just(false));

		assertRejected(HttpStatus.FORBIDDEN, Constants.IP_NOT_ALLOWED_MESSAGE);
		verify(observability).rejected(ROUTE, com.juniverse.gateway.enums.RejectionReason.IP_RULES);

		when(ipRangeService.isAllowed(ROUTE, IP)).thenReturn(Mono.just(true));
		when(rateLimiterService.consume(ROUTE, IP)).thenReturn(Mono.just(result(false, 0)));
		assertRejected(HttpStatus.TOO_MANY_REQUESTS, Constants.RATE_LIMIT_EXCEEDED_MESSAGE);
		verify(observability).rejected(ROUTE, com.juniverse.gateway.enums.RejectionReason.RATE_LIMIT);
	}

	@Test
	public void doesNotCountAcceptedRequests() {
		matchRoute();
		allowRateLimit();

		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

		verify(observability, never()).rejected(any(), any());
	}

	@Test
	public void writesTheAccessLogLineWhenTheResponseIsCommitted() {
		matchRoute();
		allowRateLimit();
		when(authenticationService.authenticate(any(), any())).thenAnswer(invocation -> {
			exchange.getAttributes().put(Constants.IDENTITY_ATTRIBUTE, "key:abc");
			return Mono.empty();
		});
		when(rateLimiterService.consumeIdentity(any(), any())).thenReturn(Mono.empty());
		org.mockito.ArgumentCaptor<com.juniverse.gateway.dto.RequestSummaryDto> summary =
				org.mockito.ArgumentCaptor.forClass(com.juniverse.gateway.dto.RequestSummaryDto.class);

		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();
		exchange.getResponse().setStatusCode(HttpStatus.OK);
		exchange.getResponse().setComplete().block();

		verify(observability).completed(summary.capture());
		com.juniverse.gateway.dto.RequestSummaryDto line = summary.getValue();
		assertEquals("GET", line.method());
		assertEquals("/api/test", line.path());
		assertEquals(ROUTE, line.route());
		assertEquals(200, line.status());
		assertEquals(IP, line.clientIp());
		assertEquals("key:abc", line.identity());
		assertEquals(exchange.getResponse().getHeaders().getFirst(Constants.CORRELATION_ID_HEADER), line.correlationId());
	}

	@Test
	public void anOptionsRequestOnARouteThatDoesNotAcceptItIsNotFound() throws Exception {
		exchange = MockServerWebExchange.from(MockServerHttpRequest.options("/api/test")
				.remoteAddress(new InetSocketAddress(InetAddress.getByName(IP), 1234)));
		when(clientIpResolver.resolve(exchange)).thenReturn(Optional.of(IP));
		Route route = Route.async().id(ROUTE).uri("http://localhost").predicate(e -> true)
				.metadata(Constants.ALLOWED_METHODS_METADATA, "GET,POST").build();
		exchange.getAttributes().put(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR, route);
		allowRateLimit();

		assertRejected(HttpStatus.NOT_FOUND, Constants.METHOD_NOT_ALLOWED_MESSAGE);
	}

	private void authenticatedAs(String identity) {
		when(authenticationService.authenticate(any(), any())).thenAnswer(invocation -> {
			exchange.getAttributes().put(Constants.IDENTITY_ATTRIBUTE, identity);
			return Mono.empty();
		});
		when(rateLimiterService.consumeIdentity(any(), any())).thenReturn(Mono.empty());
	}

	@Test
	public void reportsTheRemainingQuotaOfAnAuthenticatedCaller() {
		matchRoute();
		allowRateLimit();
		authenticatedAs("key:abc");
		when(quotaService.consume(ROUTE, "key:abc"))
				.thenReturn(Mono.just(new com.juniverse.gateway.dto.QuotaResultDto(true, 99, 4999, 0)));

		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

		assertEquals("99", exchange.getResponse().getHeaders().getFirst(Constants.QUOTA_DAILY_REMAINING_HEADER));
		assertEquals("4999", exchange.getResponse().getHeaders().getFirst(Constants.QUOTA_MONTHLY_REMAINING_HEADER));
		verify(chain).filter(any());
	}

	@Test
	public void rejectsACallerWhoseQuotaIsUsedUpAndSaysWhenToTryAgain() {
		matchRoute();
		allowRateLimit();
		authenticatedAs("jwt:billing");
		when(quotaService.consume(ROUTE, "jwt:billing"))
				.thenReturn(Mono.just(new com.juniverse.gateway.dto.QuotaResultDto(false, 0, 120, 3600)));

		assertRejected(HttpStatus.TOO_MANY_REQUESTS, Constants.QUOTA_EXCEEDED_MESSAGE);

		assertEquals("3600", exchange.getResponse().getHeaders().getFirst("Retry-After"));
		verify(observability).rejected(ROUTE, com.juniverse.gateway.enums.RejectionReason.QUOTA);
	}

	@Test
	public void passesWhenTheRouteHasNoQuotaOrTheCallerIsNotIdentified() {
		matchRoute();
		allowRateLimit();
		authenticatedAs("key:abc");
		when(quotaService.consume(ROUTE, "key:abc")).thenReturn(Mono.empty());

		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();
		verify(chain).filter(any());

		org.mockito.Mockito.reset(quotaService);
		// Stubbing calls the previous answer, which sets the identity: remove it afterwards
		when(authenticationService.authenticate(any(), any())).thenReturn(Mono.empty());
		exchange.getAttributes().remove(Constants.IDENTITY_ATTRIBUTE);
		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();
		verify(quotaService, never()).consume(any(), any());
	}

	private void matchRouteWith(com.juniverse.gateway.dto.EndpointPolicyDto policy) {
		Route route = Route.async().id(ROUTE).uri("http://localhost").predicate(e -> true)
				.metadata(Constants.ENDPOINT_POLICY_METADATA, policy).build();
		exchange.getAttributes().put(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR, route);
	}

	@Test
	public void anEndpointWithItsOwnLimitUsesItsOwnBucketInsteadOfTheOneOfTheRoute() {
		com.juniverse.gateway.dto.RateLimitConfigDto own = new com.juniverse.gateway.dto.RateLimitConfigDto(100, 300);
		matchRouteWith(new com.juniverse.gateway.dto.EndpointPolicyDto("abc123def456", null, own, null, null));
		when(rateLimiterService.consume(ROUTE + "/abc123def456", IP, own))
				.thenReturn(Mono.just(new RateLimitResultDto(true, 299, own)));

		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

		verify(rateLimiterService, never()).consume(ROUTE, IP);
		assertEquals("100", exchange.getResponse().getHeaders().getFirst(Constants.RATE_LIMIT_REPLENISH_RATE_HEADER));
	}

	@Test
	public void anEndpointThatExceedsItsOwnLimitIsRejected() {
		com.juniverse.gateway.dto.RateLimitConfigDto own = new com.juniverse.gateway.dto.RateLimitConfigDto(1, 1);
		matchRouteWith(new com.juniverse.gateway.dto.EndpointPolicyDto("k", null, own, null, null));
		when(rateLimiterService.consume(ROUTE + "/k", IP, own)).thenReturn(Mono.just(new RateLimitResultDto(false, 0, own)));

		assertRejected(HttpStatus.TOO_MANY_REQUESTS, Constants.RATE_LIMIT_EXCEEDED_MESSAGE);
	}

	@Test
	public void anEndpointWithoutItsOwnLimitSharesTheBucketOfTheRoute() {
		matchRouteWith(new com.juniverse.gateway.dto.EndpointPolicyDto("k", com.juniverse.gateway.enums.AuthMode.NONE, null,
				null, null));
		allowRateLimit();
		when(authenticationService.authenticate(any(), any(), any())).thenReturn(Mono.empty());

		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

		verify(rateLimiterService).consume(ROUTE, IP);
	}

	@Test
	public void anEndpointAuthenticatesWithItsOwnMode() {
		matchRouteWith(new com.juniverse.gateway.dto.EndpointPolicyDto("k", com.juniverse.gateway.enums.AuthMode.NONE, null,
				null, null));
		allowRateLimit();
		when(authenticationService.authenticate(any(), any(), any())).thenReturn(Mono.empty());

		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

		verify(authenticationService).authenticate(exchange, ROUTE, com.juniverse.gateway.enums.AuthMode.NONE);
		verify(authenticationService, never()).authenticate(exchange, ROUTE);
	}

	@Test
	public void anEndpointUsesItsOwnIdentityLimitAndQuota() {
		com.juniverse.gateway.dto.RateLimitConfigDto identity = new com.juniverse.gateway.dto.RateLimitConfigDto(5, 10);
		com.juniverse.gateway.dto.QuotaConfigDto quota = new com.juniverse.gateway.dto.QuotaConfigDto(100L, null);
		matchRouteWith(new com.juniverse.gateway.dto.EndpointPolicyDto("k", null, null, identity, quota));
		allowRateLimit();
		when(authenticationService.authenticate(any(), any())).thenAnswer(invocation -> {
			exchange.getAttributes().put(Constants.IDENTITY_ATTRIBUTE, "key:abc");
			return Mono.empty();
		});
		when(rateLimiterService.consumeIdentity(ROUTE + "/k", "key:abc", identity))
				.thenReturn(Mono.just(new RateLimitResultDto(true, 9, identity)));
		when(quotaService.consume(ROUTE + "/k", "key:abc", quota))
				.thenReturn(Mono.just(new com.juniverse.gateway.dto.QuotaResultDto(true, 99, -1, 0)));

		StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

		verify(rateLimiterService, never()).consumeIdentity(ROUTE, "key:abc");
		verify(quotaService, never()).consume(ROUTE, "key:abc");
		assertEquals("99", exchange.getResponse().getHeaders().getFirst(Constants.QUOTA_DAILY_REMAINING_HEADER));
	}
}
