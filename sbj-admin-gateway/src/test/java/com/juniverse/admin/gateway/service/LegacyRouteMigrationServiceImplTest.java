package com.juniverse.admin.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import com.juniverse.admin.gateway.dto.RouteEndpointRequestDto;
import com.juniverse.admin.gateway.event.RouteChangedEvent;
import com.juniverse.admin.gateway.model.Route;
import com.juniverse.admin.gateway.repository.RouteEndpointRepository;
import com.juniverse.admin.gateway.repository.RouteRepository;

/**
 * Tests for {@link LegacyRouteMigrationServiceImpl}.
 */
public class LegacyRouteMigrationServiceImplTest {

	private RouteRepository routes;

	private RouteEndpointRepository endpointRepository;

	private RouteEndpointService endpointService;

	private ApplicationEventPublisher publisher;

	private LegacyRouteMigrationServiceImpl service;

	@BeforeEach
	public void setUp() {
		routes = mock(RouteRepository.class);
		endpointRepository = mock(RouteEndpointRepository.class);
		endpointService = mock(RouteEndpointService.class);
		publisher = mock(ApplicationEventPublisher.class);
		service = new LegacyRouteMigrationServiceImpl(routes, endpointRepository, endpointService, publisher);
	}

	private static Route route(String name, String path, String methods, int strip) {
		Route route = new Route();
		route.setName(name);
		route.setPath(path);
		route.setMethods(methods);
		route.setStripPrefix(strip);
		return route;
	}

	@Test
	public void convertsTheRoutesThatHaveOnlyAPathWithoutChangingWhatTheyExpose() {
		Route route = route("placeholder", "/placeholder/posts/**,/placeholder/comments/**", "GET", 1);
		when(routes.findAll()).thenReturn(List.of(route));

		assertEquals(1, service.migrate());

		assertEquals("/placeholder", route.getPrefix());
		assertEquals("/placeholder/posts/**,/placeholder/comments/**", route.getPath());
		assertEquals(1, route.getStripPrefix());
		org.junit.jupiter.api.Assertions.assertNull(route.getMethods());
		ArgumentCaptor<List<RouteEndpointRequestDto>> endpoints = ArgumentCaptor.forClass(List.class);
		verify(endpointService).replace(isNull(), eq("placeholder"), endpoints.capture());
		assertEquals(List.of("/posts/**", "/comments/**"), endpoints.getValue().stream().map(RouteEndpointRequestDto::path).toList());
		verify(routes).save(route);
		ArgumentCaptor<RouteChangedEvent> event = ArgumentCaptor.forClass(RouteChangedEvent.class);
		verify(publisher).publishEvent(event.capture());
	}

	@Test
	public void routesThatAlreadyHaveEndpointsAreLeftAlone() {
		Route route = route("a", "/a/**", null, 0);
		when(routes.findAll()).thenReturn(List.of(route));
		when(endpointRepository.existsByRouteName("a")).thenReturn(true);

		assertEquals(0, service.migrate());

		verify(endpointService, never()).replace(any(), any(), anyList());
		verify(routes, never()).save(any());
		verify(publisher, never()).publishEvent(any());
	}

	@Test
	public void aRouteWithoutPathIsSkipped() {
		when(routes.findAll()).thenReturn(List.of(route("a", "", null, 0)));

		assertEquals(0, service.migrate());

		verify(publisher, never()).publishEvent(any());
	}

	@Test
	public void keepsThePathsWholeWhenTheyShareNoPrefix() {
		Route route = route("mixed", "/a/x/**,/b/y/**", "POST", 1);
		when(routes.findAll()).thenReturn(List.of(route));

		assertEquals(1, service.migrate());

		assertEquals("", route.getPrefix());
		assertEquals("/a/x/**,/b/y/**", route.getPath());
		assertEquals(1, route.getStripPrefix());
	}
}
