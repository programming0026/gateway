package com.juniverse.admin.gateway.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.juniverse.admin.gateway.dto.ApiKeyRequestDto;
import com.juniverse.admin.gateway.dto.IpRangeRuleRequestDto;
import com.juniverse.admin.gateway.dto.RateLimitRequestDto;
import com.juniverse.admin.gateway.dto.RequiredHeaderRequestDto;
import com.juniverse.admin.gateway.dto.RouteRequestDto;
import com.juniverse.admin.gateway.dto.RouteSecurityRequestDto;
import com.juniverse.admin.gateway.enums.AuthMode;
import com.juniverse.admin.gateway.enums.IpRuleType;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/**
 * Unit tests for the Bean Validation constraints of the request DTOs.
 */
public class RequestDtoValidationTest {

	private static ValidatorFactory factory;

	private static Validator validator;

	@BeforeAll
	public static void setUp() {
		factory = Validation.buildDefaultValidatorFactory();
		validator = factory.getValidator();
	}

	@AfterAll
	public static void tearDown() {
		factory.close();
	}

	private static <T> Set<String> invalidFields(T dto) {
		return validator.validate(dto).stream().map(ConstraintViolation::getPropertyPath).map(Object::toString)
				.collect(Collectors.toSet());
	}

	@Test
	public void validRouteHasNoViolations() {
		assertTrue(invalidFields(new RouteRequestDto("project-a", "/project-a/**", "http://project-a:8080", null, null, null, null, null, null)).isEmpty());
		assertTrue(invalidFields(new RouteRequestDto("lb", "/x", "lb://project-a", null, null, null, null, null, null)).isEmpty());
	}

	@Test
	public void invalidRouteFieldsAreReported() {
		assertEquals(Set.of("name", "path", "uri"), invalidFields(new RouteRequestDto(" ", "no-slash", "ftp://x", null, null, null, null, null, null)));
		assertEquals(Set.of("path"), invalidFields(new RouteRequestDto("a", "/has space", "http://x", null, null, null, null, null, null)));
		assertEquals(Set.of("name"), invalidFields(new RouteRequestDto("n".repeat(101), "/a", "http://x", null, null, null, null, null, null)));
	}

	@Test
	public void routeOptionsAreValidated() {
		assertTrue(invalidFields(new RouteRequestDto("a", "/a", "http://x", false,
				java.util.List.of(com.juniverse.admin.gateway.enums.RouteMethod.GET), 2, 5000, 1, true)).isEmpty());
		assertEquals(Set.of("stripPrefix"), invalidFields(new RouteRequestDto("a", "/a", "http://x", null, null, 11, null, null, null)));
		assertEquals(Set.of("stripPrefix"), invalidFields(new RouteRequestDto("a", "/a", "http://x", null, null, -1, null, null, null)));
		assertEquals(Set.of("responseTimeoutMs"), invalidFields(new RouteRequestDto("a", "/a", "http://x", null, null, null, 50, null, null)));
		assertEquals(Set.of("responseTimeoutMs"), invalidFields(new RouteRequestDto("a", "/a", "http://x", null, null, null, 300001, null, null)));
	}

	@Test
	public void routeResilienceOptionsAreValidated() {
		assertTrue(invalidFields(new RouteRequestDto("a", "/a", "http://x", null, null, null, null, 5, true)).isEmpty());
		assertEquals(Set.of("retries"), invalidFields(new RouteRequestDto("a", "/a", "http://x", null, null, null, null, 6, null)));
		assertEquals(Set.of("retries"), invalidFields(new RouteRequestDto("a", "/a", "http://x", null, null, null, null, -1, null)));
	}

	@Test
	public void corsRulesValidateOriginsHeadersAndCredentials() {
		java.util.List<String> origin = java.util.List.of("https://app.example.com");
		assertTrue(invalidFields(new com.juniverse.admin.gateway.dto.CorsRuleRequestDto("a", origin, null, null, null, true, 600, null)).isEmpty());
		assertTrue(invalidFields(new com.juniverse.admin.gateway.dto.CorsRuleRequestDto(null, java.util.List.of("*"), null, java.util.List.of("*"), null, false, null, null)).isEmpty());
		assertEquals(Set.of("allowedOrigins"), invalidFields(new com.juniverse.admin.gateway.dto.CorsRuleRequestDto("a", java.util.List.of(), null, null, null, null, null, null)));
		assertEquals(Set.of("allowedOrigins[0].<list element>"), invalidFields(new com.juniverse.admin.gateway.dto.CorsRuleRequestDto("a", java.util.List.of("app.example.com/path"), null, null, null, null, null, null)));
		assertEquals(Set.of("credentialsConsistent"), invalidFields(new com.juniverse.admin.gateway.dto.CorsRuleRequestDto("a", java.util.List.of("*"), null, null, null, true, null, null)));
		assertEquals(Set.of("maxAgeSeconds"), invalidFields(new com.juniverse.admin.gateway.dto.CorsRuleRequestDto("a", origin, null, null, null, null, 90000, null)));
	}

	@Test
	public void identityRateLimitMustBeCompleteAndPositive() {
		assertTrue(invalidFields(new RateLimitRequestDto("a", 5, 10, 50, 100, null, null, null)).isEmpty());
		assertEquals(Set.of("identityLimitConsistent"), invalidFields(new RateLimitRequestDto("a", 5, 10, 50, null, null, null, null)));
		assertEquals(Set.of("identityLimitConsistent"), invalidFields(new RateLimitRequestDto("a", 5, 10, null, 100, null, null, null)));
		assertEquals(Set.of("identityReplenishRate"), invalidFields(new RateLimitRequestDto("a", 5, 10, 0, 100, null, null, null)));
	}

	@Test
	public void ipRangeRuleRequiresAValidCidrAndType() {
		assertTrue(invalidFields(new IpRangeRuleRequestDto(null, "10.0.0.0/8", IpRuleType.DENY, null)).isEmpty());
		assertEquals(Set.of("cidr", "ruleType"), invalidFields(new IpRangeRuleRequestDto(null, "localhost", null, null)));
		assertEquals(Set.of("cidr"), invalidFields(new IpRangeRuleRequestDto("a", "", IpRuleType.ALLOW, true)));
	}

	@Test
	public void rateLimitRequiresPositiveValues() {
		assertTrue(invalidFields(new RateLimitRequestDto("a", 5, 10, null, null, null, null, null)).isEmpty());
		assertEquals(Set.of("replenishRate", "burstCapacity"), invalidFields(new RateLimitRequestDto("a", 0, -1, null, null, null, null, null)));
		assertEquals(Set.of("routeName", "replenishRate", "burstCapacity"),
				invalidFields(new RateLimitRequestDto("", null, null, null, null, null, null, null)));
	}

	@Test
	public void routeSecurityRequiresRouteAndMode() {
		assertTrue(invalidFields(new RouteSecurityRequestDto("a", AuthMode.API_KEY, null, null, null)).isEmpty());
		assertEquals(Set.of("routeName", "authMode"), invalidFields(new RouteSecurityRequestDto(null, null, null, null, null)));
	}

	@Test
	public void apiKeyExpirationMustBeInTheFuture() {
		assertTrue(invalidFields(new ApiKeyRequestDto("a", Instant.now().plusSeconds(3600), null)).isEmpty());
		assertTrue(invalidFields(new ApiKeyRequestDto("a", null, null)).isEmpty());
		assertEquals(Set.of("expirationDatetime"),
				invalidFields(new ApiKeyRequestDto("a", Instant.now().minusSeconds(3600), null)));
	}

	@Test
	public void requiredHeaderValidatesNameAndRegex() {
		assertTrue(invalidFields(new RequiredHeaderRequestDto(null, "X-Tenant-Id", "[a-z]{3}", null)).isEmpty());
		assertTrue(invalidFields(new RequiredHeaderRequestDto("a", "X-Tenant-Id", null, null)).isEmpty());
		assertEquals(Set.of("headerName"), invalidFields(new RequiredHeaderRequestDto(null, "X Tenant", null, null)));
		assertEquals(Set.of("valuePattern"), invalidFields(new RequiredHeaderRequestDto(null, "X-Id", "([unclosed", null)));
	}


	@Test
	public void quotasMustBePositive() {
		assertTrue(invalidFields(new RateLimitRequestDto("a", 5, 10, null, null, 1000L, 20000L, null)).isEmpty());
		assertEquals(Set.of("dailyQuota"), invalidFields(new RateLimitRequestDto("a", 5, 10, null, null, 0L, null, null)));
		assertEquals(Set.of("monthlyQuota"), invalidFields(new RateLimitRequestDto("a", 5, 10, null, null, null, -5L, null)));
	}

	@Test
	public void aRoutePathMayListSeveralPatterns() {
		assertTrue(invalidFields(new RouteRequestDto("a", "/p/posts/**,/p/comments/**", "http://x", null, null, null, null, null, null)).isEmpty());
		assertTrue(invalidFields(new RouteRequestDto("a", "/p/{id}", "http://x", null, null, null, null, null, null)).isEmpty());
		for (String bad : new String[] { "p/posts", "/p/posts,", "/p/posts,,/q", "/p/posts, /q", "/p/posts,q", ",/p", "/a b" }) {
			assertEquals(Set.of("path"), invalidFields(new RouteRequestDto("a", bad, "http://x", null, null, null, null, null, null)), bad);
		}
	}

	@Test
	public void aRouteWithEndpointsDoesNotNeedAPath() {
		java.util.List<com.juniverse.admin.gateway.dto.RouteEndpointRequestDto> endpoints = java.util.List
				.of(new com.juniverse.admin.gateway.dto.RouteEndpointRequestDto("/posts/**", null, null));

		assertTrue(invalidFields(new RouteRequestDto("a", null, "http://x", null, null, null, null, null, null, "/placeholder", endpoints)).isEmpty());
		assertEquals(Set.of("pathOrEndpointsGiven"), invalidFields(new RouteRequestDto("a", null, "http://x", null, null, null, null, null, null, "/p", java.util.List.of())));
		assertEquals(Set.of("path", "pathOrEndpointsGiven"), invalidFields(new RouteRequestDto("a", " ", "http://x", null, null, null, null, null, null, null, null)));
	}

	@Test
	public void thePrefixAndTheEndpointsAreValidated() {
		com.juniverse.admin.gateway.dto.RouteEndpointRequestDto good = new com.juniverse.admin.gateway.dto.RouteEndpointRequestDto("/a", null, null);
		for (String bad : new String[] { "/a b", "/a/**", "/a,/b", "/a//b" }) {
			assertEquals(Set.of("prefix"), invalidFields(new RouteRequestDto("a", null, "http://x", null, null, null, null, null, null, bad, java.util.List.of(good))), bad);
		}
		for (String badPath : new String[] { "a", "/a b", "/a,/b", "" }) {
			assertEquals(Set.of("endpoints[0].path"), invalidFields(new RouteRequestDto("a", null, "http://x", null, null, null, null, null, null, "/p",
					java.util.List.of(new com.juniverse.admin.gateway.dto.RouteEndpointRequestDto(badPath, null, null)))), badPath);
		}
	}

	private static RouteRequestDto routeWith(com.juniverse.admin.gateway.dto.EndpointLimitsDto limits) {
		return new RouteRequestDto("a", null, "http://x", null, null, null, null, null, null, "/p",
				java.util.List.of(new com.juniverse.admin.gateway.dto.RouteEndpointRequestDto("/x", null, null,
						com.juniverse.admin.gateway.enums.AuthMode.NONE, limits)));
	}

	@Test
	public void theLimitsOfAnEndpointNeedBothValuesOfEachLimitAndPositiveNumbers() {
		assertTrue(invalidFields(routeWith(null)).isEmpty());
		assertTrue(invalidFields(routeWith(new com.juniverse.admin.gateway.dto.EndpointLimitsDto(100, 200, 5, 10, 1000L, 30000L))).isEmpty());
		assertTrue(invalidFields(routeWith(new com.juniverse.admin.gateway.dto.EndpointLimitsDto(null, null, null, null, 1000L, null))).isEmpty());
		assertEquals(Set.of("endpoints[0].limits.limitsConsistent"),
				invalidFields(routeWith(new com.juniverse.admin.gateway.dto.EndpointLimitsDto(100, null, null, null, null, null))));
		assertEquals(Set.of("endpoints[0].limits.limitsConsistent"),
				invalidFields(routeWith(new com.juniverse.admin.gateway.dto.EndpointLimitsDto(null, null, null, 10, null, null))));
		assertEquals(Set.of("endpoints[0].limits.replenishRate"),
				invalidFields(routeWith(new com.juniverse.admin.gateway.dto.EndpointLimitsDto(0, 5, null, null, null, null))));
		assertEquals(Set.of("endpoints[0].limits.dailyQuota"),
				invalidFields(routeWith(new com.juniverse.admin.gateway.dto.EndpointLimitsDto(null, null, null, null, -1L, null))));
	}

	@Test
	public void theTargetPrefixOfARouteMustLookLikeAPath() {
		RouteRequestDto good = new RouteRequestDto("a", "/a/**", "http://a", null, null, null, null, null, null, null, null, "/api/v1");
		RouteRequestDto bad = new RouteRequestDto("a", "/a/**", "http://a", null, null, null, null, null, null, null, null, "/api v1/**");

		assertEquals(Set.of(), invalidFields(good));
		assertEquals(Set.of("targetPrefix"), invalidFields(bad));
	}

}
