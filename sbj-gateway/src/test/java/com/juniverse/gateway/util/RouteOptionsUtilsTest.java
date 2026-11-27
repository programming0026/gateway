package com.juniverse.gateway.util;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import com.juniverse.gateway.model.Route;

/**
 * Tests for {@link RouteOptionsUtils}.
 */
class RouteOptionsUtilsTest {

	@Test
	void routeIsEnabledUnlessExplicitlyDisabled() {
		assertTrue(RouteOptionsUtils.isEnabled(Route.builder().build()));
		assertTrue(RouteOptionsUtils.isEnabled(Route.builder().enabled(true).build()));
		assertFalse(RouteOptionsUtils.isEnabled(Route.builder().enabled(false).build()));
	}

	@Test
	void parsesMethodsIgnoringCaseSpacesDuplicatesAndUnknownNames() {
		assertArrayEquals(new HttpMethod[] { HttpMethod.GET, HttpMethod.POST },
				RouteOptionsUtils.parseMethods(" get, POST ,Get,FOO"));
	}

	@Test
	void emptyMethodsMeanEveryMethod() {
		assertEquals(0, RouteOptionsUtils.parseMethods(null).length);
		assertEquals(0, RouteOptionsUtils.parseMethods("  ").length);
		assertEquals(0, RouteOptionsUtils.parseMethods("FOO").length);
	}

	@Test
	void stripPrefixIsNeverNegative() {
		assertEquals(0, RouteOptionsUtils.stripPrefix(Route.builder().build()));
		assertEquals(0, RouteOptionsUtils.stripPrefix(Route.builder().stripPrefix(-3).build()));
		assertEquals(2, RouteOptionsUtils.stripPrefix(Route.builder().stripPrefix(2).build()));
	}

	@Test
	void timeoutDefaultsWhenMissingOrNotPositive() {
		assertEquals(-1, RouteOptionsUtils.responseTimeoutMs(Route.builder().build()));
		assertEquals(-1, RouteOptionsUtils.responseTimeoutMs(Route.builder().responseTimeoutMs(0).build()));
		assertEquals(1500, RouteOptionsUtils.responseTimeoutMs(Route.builder().responseTimeoutMs(1500).build()));
	}

	@Test
	void retriesAreClampedBetweenZeroAndTheMaximum() {
		assertEquals(0, RouteOptionsUtils.retries(Route.builder().build()));
		assertEquals(0, RouteOptionsUtils.retries(Route.builder().retries(-2).build()));
		assertEquals(3, RouteOptionsUtils.retries(Route.builder().retries(3).build()));
		assertEquals(Constants.MAX_ROUTE_RETRIES, RouteOptionsUtils.retries(Route.builder().retries(100).build()));
	}

	@Test
	void circuitBreakerIsOffUnlessEnabled() {
		assertFalse(RouteOptionsUtils.isCircuitBreakerEnabled(Route.builder().build()));
		assertFalse(RouteOptionsUtils.isCircuitBreakerEnabled(Route.builder().circuitBreakerEnabled(false).build()));
		assertTrue(RouteOptionsUtils.isCircuitBreakerEnabled(Route.builder().circuitBreakerEnabled(true).build()));
	}

	@Test
	void aRoutePathMayListSeveralPatternsSeparatedByCommas() {
		org.junit.jupiter.api.Assertions.assertArrayEquals(new String[] { "/p/posts/**", "/p/comments/**" },
				RouteOptionsUtils.parsePaths(" /p/posts/** , /p/comments/**,, "));
		org.junit.jupiter.api.Assertions.assertArrayEquals(new String[] { "/a/**" }, RouteOptionsUtils.parsePaths("/a/**"));
		assertEquals(0, RouteOptionsUtils.parsePaths(null).length);
		assertEquals(0, RouteOptionsUtils.parsePaths(" , ").length);
	}

	@Test
	void anEndpointPathIsThePrefixOfTheRouteFollowedByItsOwnPath() {
		com.juniverse.gateway.model.RouteEndpoint endpoint = com.juniverse.gateway.model.RouteEndpoint.builder()
				.path("/posts/**").build();

		assertEquals("/placeholder/posts/**",
				RouteOptionsUtils.endpointPath(Route.builder().prefix("/placeholder").build(), endpoint));
		assertEquals("/posts/**", RouteOptionsUtils.endpointPath(Route.builder().prefix("").build(), endpoint));
		assertEquals("/posts/**", RouteOptionsUtils.endpointPath(Route.builder().build(), endpoint));
	}

	@Test
	void anEndpointIsEnabledUnlessExplicitlyDisabled() {
		assertTrue(RouteOptionsUtils.isEnabled(com.juniverse.gateway.model.RouteEndpoint.builder().build()));
		assertTrue(RouteOptionsUtils.isEnabled(com.juniverse.gateway.model.RouteEndpoint.builder().enabled(true).build()));
		assertFalse(RouteOptionsUtils.isEnabled(com.juniverse.gateway.model.RouteEndpoint.builder().enabled(false).build()));
	}

	private static com.juniverse.gateway.model.RouteEndpoint.RouteEndpointBuilder endpointOf(String path, String methods) {
		return com.juniverse.gateway.model.RouteEndpoint.builder().path(path).methods(methods);
	}

	@Test
	void anEndpointWithoutOwnSettingsUsesThePolicyOfItsRoute() {
		assertTrue(RouteOptionsUtils.endpointPolicy(endpointOf("/a", "GET").build()).isEmpty());
	}

	@Test
	void anEndpointOverridesOnlyWhatItSets() {
		com.juniverse.gateway.dto.EndpointPolicyDto policy = RouteOptionsUtils.endpointPolicy(endpointOf("/a", "GET")
				.authMode("none").replenishRate(100).burstCapacity(200).dailyQuota(5000L).build()).orElseThrow();

		assertEquals(com.juniverse.gateway.enums.AuthMode.NONE, policy.authMode());
		assertEquals(new com.juniverse.gateway.dto.RateLimitConfigDto(100, 200), policy.client());
		org.junit.jupiter.api.Assertions.assertNull(policy.identity());
		assertEquals(new com.juniverse.gateway.dto.QuotaConfigDto(5000L, null), policy.quota());
	}

	@Test
	void aLimitNeedsBothValuesAndAPositiveQuotaOrItIsIgnored() {
		assertTrue(RouteOptionsUtils.endpointPolicy(endpointOf("/a", null).replenishRate(10).build()).isEmpty());
		assertTrue(RouteOptionsUtils.endpointPolicy(endpointOf("/a", null).replenishRate(0).burstCapacity(5)
				.identityReplenishRate(1).dailyQuota(0L).monthlyQuota(-3L).build()).isEmpty());
		assertTrue(RouteOptionsUtils.endpointPolicy(endpointOf("/a", null).authMode("bogus").build()).isEmpty());
	}

	@Test
	void theKeyOfAnEndpointIsStableAndDoesNotDependOnTheOrderOfItsMethods() {
		String key = RouteOptionsUtils.endpointKey(endpointOf("/a", "GET,POST").build());

		assertEquals(12, key.length());
		assertEquals(key, RouteOptionsUtils.endpointKey(endpointOf(" /a ", "post, get").build()));
		org.junit.jupiter.api.Assertions.assertNotEquals(key, RouteOptionsUtils.endpointKey(endpointOf("/a", "GET").build()));
		org.junit.jupiter.api.Assertions.assertNotEquals(key, RouteOptionsUtils.endpointKey(endpointOf("/b", "GET,POST").build()));
	}

	@Test
	public void targetPrefixIsNormalizedAndEmptyWhenNotSet() {
		Route route = new Route();
		assertEquals("", RouteOptionsUtils.targetPrefix(route));
		route.setTargetPrefix("  ");
		assertEquals("", RouteOptionsUtils.targetPrefix(route));
		route.setTargetPrefix("/");
		assertEquals("", RouteOptionsUtils.targetPrefix(route));
		route.setTargetPrefix("api");
		assertEquals("/api", RouteOptionsUtils.targetPrefix(route));
		route.setTargetPrefix(" /v1/api// ");
		assertEquals("/v1/api", RouteOptionsUtils.targetPrefix(route));
	}

}
