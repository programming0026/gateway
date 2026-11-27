package com.juniverse.admin.gateway.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.juniverse.admin.gateway.dto.LegacyConversionDto;
import com.juniverse.admin.gateway.dto.RouteEndpointRequestDto;
import com.juniverse.admin.gateway.enums.RouteMethod;
import com.juniverse.admin.gateway.exception.ServicioException;

/**
 * Tests for {@link RouteEndpointUtils}.
 */
public class RouteEndpointUtilsTest {

	private static RouteEndpointRequestDto endpoint(String path, RouteMethod... methods) {
		return new RouteEndpointRequestDto(path, List.of(methods), true);
	}

	@Test
	public void normalizesThePrefix() {
		assertEquals("", RouteEndpointUtils.normalizePrefix(null));
		assertEquals("", RouteEndpointUtils.normalizePrefix("  "));
		assertEquals("", RouteEndpointUtils.normalizePrefix("/"));
		assertEquals("/placeholder", RouteEndpointUtils.normalizePrefix("placeholder"));
		assertEquals("/placeholder", RouteEndpointUtils.normalizePrefix("/placeholder/"));
		assertEquals("/team/placeholder", RouteEndpointUtils.normalizePrefix(" /team/placeholder// "));
	}

	@Test
	public void countsTheSegmentsOfThePrefix() {
		assertEquals(0, RouteEndpointUtils.segments(""));
		assertEquals(1, RouteEndpointUtils.segments("/placeholder"));
		assertEquals(2, RouteEndpointUtils.segments("/team/placeholder"));
	}

	@Test
	public void joinsThePublicPathsOfTheEndpoints() {
		assertEquals("/placeholder/posts/**,/placeholder/comments/**", RouteEndpointUtils.joinPaths("/placeholder",
				List.of(endpoint("/posts/**"), endpoint(" /comments/** "))));
		assertEquals("/a", RouteEndpointUtils.joinPaths("", List.of(endpoint("/a"))));
	}

	@Test
	public void refusesPathsThatDoNotFitTheRoutePath() {
		List<RouteEndpointRequestDto> many = java.util.stream.IntStream.range(0, 30)
				.mapToObj(i -> endpoint("/a-long-endpoint-path-" + i + "/**")).toList();

		assertThrows(ServicioException.class, () -> RouteEndpointUtils.joinPaths("/prefix", many));
	}

	@Test
	public void refusesTheSamePathWithTheSameMethodsTwice() {
		assertThrows(ServicioException.class, () -> RouteEndpointUtils.requireNoDuplicates(
				List.of(endpoint("/posts", RouteMethod.POST, RouteMethod.GET), endpoint("/posts", RouteMethod.GET, RouteMethod.POST))));
		assertThrows(ServicioException.class,
				() -> RouteEndpointUtils.requireNoDuplicates(List.of(endpoint("/posts"), endpoint("/posts"))));
	}

	@Test
	public void theSamePathMayAppearWithDifferentMethods() {
		RouteEndpointUtils.requireNoDuplicates(
				List.of(endpoint("/posts", RouteMethod.GET), endpoint("/posts", RouteMethod.POST), endpoint("/posts")));
	}

	@Test
	public void convertsARouteWithAPrefixToTheSameExposure() {
		LegacyConversionDto conversion = RouteEndpointUtils
				.convertLegacy("/placeholder/posts/**,/placeholder/comments/**", "GET", 1).orElseThrow();

		assertEquals("/placeholder", conversion.prefix());
		assertEquals(1, conversion.stripPrefix());
		assertEquals(List.of("/posts/**", "/comments/**"), conversion.endpoints().stream().map(RouteEndpointRequestDto::path).toList());
		assertEquals(List.of(RouteMethod.GET), conversion.endpoints().get(0).methods());
		assertEquals("/placeholder/posts/**,/placeholder/comments/**",
				RouteEndpointUtils.joinPaths(conversion.prefix(), conversion.endpoints()));
	}

	@Test
	public void aRouteWithoutStripPrefixKeepsItsPathsWhole() {
		LegacyConversionDto conversion = RouteEndpointUtils.convertLegacy("/orders/**", null, 0).orElseThrow();

		assertEquals("", conversion.prefix());
		assertEquals(0, conversion.stripPrefix());
		assertEquals("/orders/**", conversion.endpoints().get(0).path());
		assertTrue(conversion.endpoints().get(0).methods().isEmpty());
	}

	@Test
	public void whenThePatternsDoNotShareThePrefixNoPrefixIsTakenButTheStripIsKept() {
		LegacyConversionDto conversion = RouteEndpointUtils.convertLegacy("/a/x/**,/b/y/**", null, 1).orElseThrow();

		assertEquals("", conversion.prefix());
		assertEquals(1, conversion.stripPrefix());
		assertEquals(List.of("/a/x/**", "/b/y/**"), conversion.endpoints().stream().map(RouteEndpointRequestDto::path).toList());
	}

	@Test
	public void aWildcardOrTemplateIsNeverTakenAsPrefixNorAPathThatIsOnlyThePrefix() {
		assertEquals("", RouteEndpointUtils.convertLegacy("/{tenant}/orders/**", null, 1).orElseThrow().prefix());
		assertEquals("", RouteEndpointUtils.convertLegacy("/placeholder", null, 1).orElseThrow().prefix());
		assertEquals("", RouteEndpointUtils.convertLegacy("/placeholder/", null, 1).orElseThrow().prefix());
		assertEquals("", RouteEndpointUtils.convertLegacy("/a/**", null, 3).orElseThrow().prefix());
	}

	@Test
	public void ignoresUnknownMethodsAndRoutesWithoutPath() {
		assertEquals(List.of(RouteMethod.GET, RouteMethod.POST),
				RouteEndpointUtils.convertLegacy("/a/**", "GET, POST, FOO", 0).orElseThrow().endpoints().get(0).methods());
		assertTrue(RouteEndpointUtils.convertLegacy("", null, 0).isEmpty());
		assertTrue(RouteEndpointUtils.convertLegacy(null, null, 0).isEmpty());
	}

	@Test
	public void theSamePathWithDifferentMethodsAppearsOnceInThePublicPath() {
		assertEquals("/p/orders,/p/orders/{id}", RouteEndpointUtils.joinPaths("/p", List.of(endpoint("/orders", RouteMethod.GET),
				endpoint("/orders", RouteMethod.POST), endpoint("/orders/{id}", RouteMethod.GET))));
	}
}
