package com.juniverse.admin.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import com.juniverse.admin.gateway.dto.RouteEndpointRequestDto;
import com.juniverse.admin.gateway.dto.RouteDto;
import com.juniverse.admin.gateway.dto.RouteRequestDto;
import com.juniverse.admin.gateway.enums.RouteChangeType;
import com.juniverse.admin.gateway.enums.RouteMethod;
import com.juniverse.admin.gateway.event.RouteChangedEvent;
import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.model.Route;
import com.juniverse.admin.gateway.repository.RouteRepository;

/**
 * Unit tests for {@link RouteServiceImpl}.
 */
public class RouteServiceImplTest {

	private RouteRepository routeRepository;

	private RouteReferenceService routeReferenceService;

	private RouteEndpointService routeEndpointService;

	private ApplicationEventPublisher eventPublisher;

	private RouteServiceImpl service;

	@BeforeEach
	public void setUp() {
		routeRepository = mock(RouteRepository.class);
		routeReferenceService = mock(RouteReferenceService.class);
		eventPublisher = mock(ApplicationEventPublisher.class);
		routeEndpointService = mock(RouteEndpointService.class);
		when(routeEndpointService.replace(any(), any(), any())).thenReturn(List.of());
		service = new RouteServiceImpl(routeRepository, routeReferenceService, routeEndpointService, eventPublisher);
		when(routeRepository.save(any(Route.class))).thenAnswer(invocation -> {
			Route route = invocation.getArgument(0);
			if (route.getId() == null) {
				route.setId(10L);
			}
			return route;
		});
	}

	private static Route route(Long id, String name) {
		Route route = new Route();
		route.setId(id);
		route.setName(name);
		route.setPath("/old/**");
		route.setUri("http://old");
		return route;
	}

	private RouteChangedEvent publishedEvent() {
		ArgumentCaptor<RouteChangedEvent> captor = ArgumentCaptor.forClass(RouteChangedEvent.class);
		verify(eventPublisher).publishEvent(captor.capture());
		return captor.getValue();
	}

	@Test
	public void createsARouteAndPublishesAnEvent() {
		RouteDto created = service.create(new RouteRequestDto(" project-a ", "/a/**", "http://a", null, null, null, null, null, null));

		assertEquals(10L, created.id());
		assertEquals("project-a", created.name());
		assertEquals(RouteChangeType.CREATED, publishedEvent().getChangeType());
		assertEquals(10L, publishedEvent().getRouteId());
	}

	@Test
	public void storesAndReturnsTheRouteOptions() {
		RouteDto created = service.create(new RouteRequestDto("a", "/a/**", "http://a", false,
				java.util.List.of(com.juniverse.admin.gateway.enums.RouteMethod.GET,
						com.juniverse.admin.gateway.enums.RouteMethod.POST,
						com.juniverse.admin.gateway.enums.RouteMethod.GET),
				1, 2500, 3, true));

		assertEquals(false, created.enabled());
		assertEquals(java.util.List.of(com.juniverse.admin.gateway.enums.RouteMethod.GET,
				com.juniverse.admin.gateway.enums.RouteMethod.POST), created.methods());
		assertEquals(1, created.stripPrefix());
		assertEquals(2500, created.responseTimeoutMs());
	}

	@Test
	public void theOptionsDefaultToTheCurrentBehaviour() {
		RouteDto created = service.create(new RouteRequestDto("a", "/a/**", "http://a", null, java.util.List.of(), null, null, null, null));

		assertEquals(true, created.enabled());
		assertEquals(java.util.List.of(), created.methods());
		assertEquals(0, created.stripPrefix());
		assertEquals(null, created.responseTimeoutMs());
	}

	@Test
	public void theResilienceOptionsDefaultToOffAndAreStoredWhenGiven() {
		RouteDto plain = service.create(new RouteRequestDto("a", "/a/**", "http://a", null, null, null, null, null, null));
		RouteDto protectedRoute = service.create(new RouteRequestDto("b", "/b/**", "http://b", null, null, null, null, 2, true));

		assertEquals(0, plain.retries());
		assertEquals(false, plain.circuitBreakerEnabled());
		assertEquals(2, protectedRoute.retries());
		assertEquals(true, protectedRoute.circuitBreakerEnabled());
	}

	@Test
	public void rejectsADuplicatedName() {
		when(routeRepository.existsByName("a")).thenReturn(true);

		ServicioException ex = assertThrows(ServicioException.class,
				() -> service.create(new RouteRequestDto("a", "/a", "http://a", null, null, null, null, null, null)));

		assertEquals(HttpStatus.CONFLICT, ex.getStatus());
		verify(routeRepository, never()).save(any());
		verify(eventPublisher, never()).publishEvent(any(Object.class));
	}

	@Test
	public void updatesARouteKeepingItsNameWithoutCheckingReferences() {
		when(routeRepository.findById(1L)).thenReturn(Optional.of(route(1L, "a")));

		RouteDto updated = service.update(1L, new RouteRequestDto("a", "/new/**", "http://new", null, null, null, null, null, null));

		assertEquals("/new/**", updated.path());
		verify(routeReferenceService, never()).isReferenced(any());
		assertEquals(RouteChangeType.UPDATED, publishedEvent().getChangeType());
	}

	@Test
	public void renamesAnUnreferencedRoute() {
		when(routeRepository.findById(1L)).thenReturn(Optional.of(route(1L, "a")));
		when(routeReferenceService.isReferenced("a")).thenReturn(false);

		RouteDto updated = service.update(1L, new RouteRequestDto("b", "/b", "http://b", null, null, null, null, null, null));

		assertEquals("b", updated.name());
	}

	@Test
	public void refusesToRenameAReferencedRoute() {
		when(routeRepository.findById(1L)).thenReturn(Optional.of(route(1L, "a")));
		when(routeReferenceService.isReferenced("a")).thenReturn(true);

		ServicioException ex = assertThrows(ServicioException.class,
				() -> service.update(1L, new RouteRequestDto("b", "/b", "http://b", null, null, null, null, null, null)));

		assertEquals(HttpStatus.CONFLICT, ex.getStatus());
		verify(eventPublisher, never()).publishEvent(any(Object.class));
	}

	@Test
	public void refusesToRenameToANameUsedByAnotherRoute() {
		when(routeRepository.findById(1L)).thenReturn(Optional.of(route(1L, "a")));
		when(routeRepository.existsByNameAndIdNot("b", 1L)).thenReturn(true);

		ServicioException ex = assertThrows(ServicioException.class,
				() -> service.update(1L, new RouteRequestDto("b", "/b", "http://b", null, null, null, null, null, null)));

		assertEquals(HttpStatus.CONFLICT, ex.getStatus());
	}

	@Test
	public void deletesAnUnreferencedRoute() {
		Route route = route(1L, "a");
		when(routeRepository.findById(1L)).thenReturn(Optional.of(route));

		service.delete(1L);

		verify(routeRepository).delete(route);
		assertEquals(RouteChangeType.DELETED, publishedEvent().getChangeType());
	}

	@Test
	public void refusesToDeleteAReferencedRoute() {
		when(routeRepository.findById(1L)).thenReturn(Optional.of(route(1L, "a")));
		when(routeReferenceService.isReferenced("a")).thenReturn(true);

		ServicioException ex = assertThrows(ServicioException.class, () -> service.delete(1L));

		assertEquals(HttpStatus.CONFLICT, ex.getStatus());
		verify(routeRepository, never()).delete(any(Route.class));
	}

	@Test
	public void missingRouteIsA404() {
		when(routeRepository.findById(99L)).thenReturn(Optional.empty());

		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServicioException.class, () -> service.findById(99L)).getStatus());
		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServicioException.class,
				() -> service.update(99L, new RouteRequestDto("a", "/a", "http://a", null, null, null, null, null, null))).getStatus());
		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServicioException.class, () -> service.delete(99L)).getStatus());
	}

	@Test
	public void listsRoutesInPages() {
		when(routeRepository.findAll(any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of(route(1L, "a"), route(2L, "b"))));

		var page = service.findAll(0, 20);

		assertEquals(2, page.content().size());
		assertEquals(2, page.totalElements());
		verify(routeRepository).findAll(eq(org.springframework.data.domain.PageRequest.of(0, 20,
				org.springframework.data.domain.Sort.by("id"))));
	}


	private static RouteRequestDto withEndpoints(String name, String prefix, Integer stripPrefix,
			RouteEndpointRequestDto... endpoints) {
		return new RouteRequestDto(name, null, "http://a", null, null, stripPrefix, null, null, null, prefix, List.of(endpoints));
	}

	private static RouteEndpointRequestDto endpoint(String path, RouteMethod... methods) {
		return new RouteEndpointRequestDto(path, List.of(methods), true);
	}

	@Test
	public void aRouteWithEndpointsExposesTheirPublicPathsAndStripsThePrefix() {
		RouteDto created = service.create(withEndpoints("placeholder", "placeholder/", null, endpoint("/posts/**", RouteMethod.GET, RouteMethod.POST),
				endpoint("/comments/**", RouteMethod.GET)));

		assertEquals("/placeholder", created.prefix());
		assertEquals("/placeholder/posts/**,/placeholder/comments/**", created.path());
		assertEquals(1, created.stripPrefix());
		assertEquals(List.of(), created.methods());
		org.mockito.Mockito.verify(routeEndpointService).replace(org.mockito.ArgumentMatchers.isNull(),
				org.mockito.ArgumentMatchers.eq("placeholder"), org.mockito.ArgumentMatchers.anyList());
	}

	@Test
	public void theSegmentsToStripCanBeGivenWhenThereIsNoPrefix() {
		RouteDto created = service.create(withEndpoints("a", null, 2, endpoint("/x/y/z/**")));

		assertEquals("", created.prefix());
		assertEquals("/x/y/z/**", created.path());
		assertEquals(2, created.stripPrefix());
	}

	@Test
	public void aPrefixOfSeveralSegmentsStripsAllOfThem() {
		assertEquals(2, service.create(withEndpoints("a", "/team/placeholder", null, endpoint("/posts/**"))).stripPrefix());
	}

	@Test
	public void refusesTheSameEndpointTwice() {
		assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ServicioException.class, () -> service.create(
				withEndpoints("a", "/p", null, endpoint("/x", RouteMethod.GET), endpoint("/x", RouteMethod.GET)))).getStatus());
		org.mockito.Mockito.verify(routeRepository, org.mockito.Mockito.never()).save(org.mockito.ArgumentMatchers.any());
	}

	@Test
	public void updatingWithEndpointsReplacesThemUnderTheNewName() {
		Route existing = new Route();
		existing.setId(1L);
		existing.setName("old");
		when(routeRepository.findById(1L)).thenReturn(java.util.Optional.of(existing));

		service.update(1L, withEndpoints("new", "/p", null, endpoint("/x")));

		org.mockito.Mockito.verify(routeEndpointService).replace(org.mockito.ArgumentMatchers.eq("old"),
				org.mockito.ArgumentMatchers.eq("new"), org.mockito.ArgumentMatchers.anyList());
	}

	@Test
	public void updatingWithoutEndpointsGoesBackToAPathAndRemovesThem() {
		Route existing = new Route();
		existing.setId(1L);
		existing.setName("a");
		existing.setPrefix("/p");
		when(routeRepository.findById(1L)).thenReturn(java.util.Optional.of(existing));

		RouteDto updated = service.update(1L, new RouteRequestDto("a", "/a/**", "http://a", null, List.of(RouteMethod.GET), 0, null, null, null));

		assertEquals("", updated.prefix());
		assertEquals("/a/**", updated.path());
		assertEquals(List.of(RouteMethod.GET), updated.methods());
		org.mockito.Mockito.verify(routeEndpointService).replace("a", "a", List.of());
	}

	@Test
	public void deletingARouteDeletesItsEndpoints() {
		Route existing = new Route();
		existing.setId(1L);
		existing.setName("a");
		when(routeRepository.findById(1L)).thenReturn(java.util.Optional.of(existing));

		service.delete(1L);

		org.mockito.Mockito.verify(routeEndpointService).deleteByRoute("a");
	}

	@Test
	public void theEndpointsOfARouteAreReturnedWithIt() {
		Route existing = new Route();
		existing.setId(1L);
		existing.setName("a");
		existing.setPrefix("/p");
		when(routeRepository.findById(1L)).thenReturn(java.util.Optional.of(existing));
		com.juniverse.admin.gateway.dto.RouteEndpointDto stored = new com.juniverse.admin.gateway.dto.RouteEndpointDto(5L, "/x", List.of(), true);
		when(routeEndpointService.findByRoutes(List.of("a"))).thenReturn(java.util.Map.of("a", List.of(stored)));

		RouteDto found = service.findById(1L);

		assertEquals("/p", found.prefix());
		assertEquals(List.of(stored), found.endpoints());
	}

	@Test
	public void theTargetPrefixIsNormalizedAndStoredWithTheRoute() {
		RouteRequestDto request = new RouteRequestDto("jsonmock", null, "https://jsonmock.hackerrank.com", true, List.of(), null, null,
				null, null, "/jsonmock", List.of(endpoint("/countries/**", RouteMethod.GET)), "api/");

		RouteDto created = service.create(request);

		assertEquals("/api", created.targetPrefix());
		assertEquals("/jsonmock/countries/**", created.path());
		assertEquals(1, created.stripPrefix());
	}

	@Test
	public void withoutATargetPrefixNothingIsAdded() {
		assertEquals("", service.create(withEndpoints("a", "/a", null, endpoint("/x/**"))).targetPrefix());
	}

}
