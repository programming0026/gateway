package com.juniverse.admin.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import com.juniverse.admin.gateway.dto.RouteEndpointDto;
import com.juniverse.admin.gateway.dto.RouteEndpointRequestDto;
import com.juniverse.admin.gateway.enums.RouteMethod;
import com.juniverse.admin.gateway.model.RouteEndpoint;
import com.juniverse.admin.gateway.repository.RouteEndpointRepository;

/**
 * Tests for {@link RouteEndpointServiceImpl}.
 */
public class RouteEndpointServiceImplTest {

	private RouteEndpointRepository repository;

	private RouteEndpointServiceImpl service;

	@BeforeEach
	public void setUp() {
		repository = mock(RouteEndpointRepository.class);
		service = new RouteEndpointServiceImpl(repository);
		when(repository.save(any(RouteEndpoint.class))).thenAnswer(invocation -> {
			RouteEndpoint endpoint = invocation.getArgument(0);
			endpoint.setId((long) (endpoint.getPosition() + 1));
			return endpoint;
		});
	}

	private static RouteEndpoint stored(String route, String path, String methods) {
		RouteEndpoint endpoint = new RouteEndpoint();
		endpoint.setRouteName(route);
		endpoint.setPath(path);
		endpoint.setMethods(methods);
		return endpoint;
	}

	@Test
	public void replacesTheEndpointsKeepingTheirOrderAndMethods() {
		List<RouteEndpointDto> saved = service.replace(null, "placeholder", List.of(
				new RouteEndpointRequestDto(" /posts/** ", List.of(RouteMethod.GET, RouteMethod.POST, RouteMethod.GET), true),
				new RouteEndpointRequestDto("/comments/**", List.of(), false)));

		InOrder order = inOrder(repository);
		order.verify(repository).deleteByRouteName("placeholder");
		ArgumentCaptor<RouteEndpoint> captor = ArgumentCaptor.forClass(RouteEndpoint.class);
		order.verify(repository, times(2)).save(captor.capture());
		assertEquals("/posts/**", captor.getAllValues().get(0).getPath());
		assertEquals("GET,POST", captor.getAllValues().get(0).getMethods());
		assertEquals(0, captor.getAllValues().get(0).getPosition());
		assertEquals(null, captor.getAllValues().get(1).getMethods());
		assertEquals(false, captor.getAllValues().get(1).isEnabled());
		assertEquals(1, captor.getAllValues().get(1).getPosition());
		assertEquals(List.of(RouteMethod.GET, RouteMethod.POST), saved.get(0).methods());
		assertEquals(List.of(), saved.get(1).methods());
	}

	@Test
	public void renamingAlsoRemovesTheEndpointsUnderTheOldName() {
		service.replace("old", "new", List.of(new RouteEndpointRequestDto("/a", null, null)));

		verify(repository).deleteByRouteName("old");
		verify(repository).deleteByRouteName("new");
	}

	@Test
	public void sendingNoEndpointsLeavesTheRouteWithoutThem() {
		assertTrue(service.replace(null, "a", List.of()).isEmpty());

		verify(repository).deleteByRouteName("a");
		verify(repository, never()).save(any());
	}

	@Test
	public void findsTheEndpointsOfSeveralRoutesGroupedByRoute() {
		when(repository.findByRouteNameInOrderByPositionAscIdAsc(List.of("a", "b"))).thenReturn(
				List.of(stored("a", "/one", "GET"), stored("b", "/x", null), stored("a", "/two", "FOO,POST")));

		Map<String, List<RouteEndpointDto>> byRoute = service.findByRoutes(List.of("a", "b"));

		assertEquals(List.of("/one", "/two"), byRoute.get("a").stream().map(RouteEndpointDto::path).toList());
		assertEquals(List.of(RouteMethod.POST), byRoute.get("a").get(1).methods());
		assertEquals(List.of(), byRoute.get("b").get(0).methods());
		assertTrue(!byRoute.containsKey("c"));
	}

	@Test
	public void doesNotQueryWhenThereAreNoRoutes() {
		assertTrue(service.findByRoutes(List.of()).isEmpty());

		verify(repository, never()).findByRouteNameInOrderByPositionAscIdAsc(any());
	}

	@Test
	public void deletesTheEndpointsOfARoute() {
		service.deleteByRoute("a");

		verify(repository).deleteByRouteName("a");
	}

	@Test
	public void storesAndReturnsWhatAnEndpointSetsForItself() {
		com.juniverse.admin.gateway.dto.EndpointLimitsDto limits = new com.juniverse.admin.gateway.dto.EndpointLimitsDto(100,
				200, null, null, 5000L, null);

		List<RouteEndpointDto> saved = service.replace(null, "a", List.of(new RouteEndpointRequestDto("/busy/**",
				List.of(RouteMethod.GET), true, com.juniverse.admin.gateway.enums.AuthMode.NONE, limits)));

		ArgumentCaptor<RouteEndpoint> captor = ArgumentCaptor.forClass(RouteEndpoint.class);
		verify(repository).save(captor.capture());
		assertEquals(com.juniverse.admin.gateway.enums.AuthMode.NONE, captor.getValue().getAuthMode());
		assertEquals(100, captor.getValue().getReplenishRate());
		assertEquals(200, captor.getValue().getBurstCapacity());
		assertEquals(5000L, captor.getValue().getDailyQuota());
		assertEquals(null, captor.getValue().getIdentityReplenishRate());
		assertEquals(com.juniverse.admin.gateway.enums.AuthMode.NONE, saved.get(0).authMode());
		assertEquals(limits, saved.get(0).limits());
	}

	@Test
	public void anEndpointWithoutOwnSettingsUsesThoseOfItsRoute() {
		List<RouteEndpointDto> saved = service.replace(null, "a",
				List.of(new RouteEndpointRequestDto("/x", null, null)));

		assertEquals(null, saved.get(0).authMode());
		assertEquals(null, saved.get(0).limits());
	}

	@Test
	public void emptyLimitsAreTheSameAsNoLimits() {
		List<RouteEndpointDto> saved = service.replace(null, "a", List.of(new RouteEndpointRequestDto("/x", null, true, null,
				new com.juniverse.admin.gateway.dto.EndpointLimitsDto(null, null, null, null, null, null))));

		assertEquals(null, saved.get(0).limits());
	}
}
