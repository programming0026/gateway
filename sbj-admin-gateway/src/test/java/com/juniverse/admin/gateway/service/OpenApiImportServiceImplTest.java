package com.juniverse.admin.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import com.juniverse.admin.gateway.client.OpenApiDocumentLoader;
import com.juniverse.admin.gateway.dto.OpenApiImportRequestDto;
import com.juniverse.admin.gateway.dto.OpenApiImportResultDto;
import com.juniverse.admin.gateway.dto.OpenApiPlanDto;
import com.juniverse.admin.gateway.dto.RouteEndpointRequestDto;
import com.juniverse.admin.gateway.enums.AuthMode;
import com.juniverse.admin.gateway.enums.OpenApiImportMode;
import com.juniverse.admin.gateway.enums.RouteChangeType;
import com.juniverse.admin.gateway.event.RouteChangedEvent;
import com.juniverse.admin.gateway.model.RequiredHeader;
import com.juniverse.admin.gateway.model.Route;
import com.juniverse.admin.gateway.model.RouteSecurity;
import com.juniverse.admin.gateway.repository.RequiredHeaderRepository;
import com.juniverse.admin.gateway.repository.RouteRepository;
import com.juniverse.admin.gateway.repository.RouteSecurityRepository;

/**
 * Tests for {@link OpenApiImportServiceImpl} with the real parser and planner.
 */
public class OpenApiImportServiceImplTest {

	private static final String DOC = """
			openapi: 3.0.0
			info: {title: Orders}
			servers: [{url: 'http://orders:8080/v1'}]
			paths:
			  /orders:
			    get:
			      operationId: list
			      parameters: [{name: X-Tenant, in: header, required: true}]
			      security: [{k: []}]
			    post: {operationId: create}
			components:
			  securitySchemes:
			    k: {type: apiKey, in: header, name: X-API-Key}
			""";

	private OpenApiDocumentLoader loader;

	private RouteRepository routes;

	private RouteSecurityRepository securities;

	private RequiredHeaderRepository headers;

	private ApplicationEventPublisher publisher;

	private RouteEndpointService routeEndpointService;

	private OpenApiImportServiceImpl service;

	@BeforeEach
	public void setUp() {
		loader = mock(OpenApiDocumentLoader.class);
		routes = mock(RouteRepository.class);
		securities = mock(RouteSecurityRepository.class);
		headers = mock(RequiredHeaderRepository.class);
		publisher = mock(ApplicationEventPublisher.class);
		routeEndpointService = mock(RouteEndpointService.class);
		when(routes.findAll()).thenReturn(List.of());
		service = new OpenApiImportServiceImpl(loader, new JacksonOpenApiDocumentParser(), new OpenApiPlannerImpl(), routes,
				securities, headers, routeEndpointService, publisher);
	}

	private static OpenApiImportRequestDto request(OpenApiImportMode mode) {
		return new OpenApiImportRequestDto(null, DOC, "/orders", mode, null, null, null, null);
	}

	@Test
	public void previewChangesNothing() {
		OpenApiPlanDto plan = service.preview(request(OpenApiImportMode.PER_OPERATION));

		assertEquals(2, plan.newCount());
		verify(routes, never()).save(any());
		verify(securities, never()).save(any());
		verify(headers, never()).save(any());
		verify(publisher, never()).publishEvent(any());
	}

	@Test
	public void importCreatesTheRoutesTheirSecurityAndTheirHeaders() {
		OpenApiImportResultDto result = service.importRoutes(request(OpenApiImportMode.PER_OPERATION));

		assertEquals(List.of("orders-list", "orders-create"), result.createdRoutes());
		assertEquals(1, result.securitiesCreated());
		assertEquals(1, result.headersCreated());
		ArgumentCaptor<Route> route = ArgumentCaptor.forClass(Route.class);
		verify(routes, times(2)).save(route.capture());
		Route first = route.getAllValues().get(0);
		assertEquals("/orders/v1/orders", first.getPath());
		assertEquals("http://orders:8080", first.getUri());
		assertEquals("GET", first.getMethods());
		assertEquals(1, first.getStripPrefix());
		assertTrue(first.isEnabled());
		ArgumentCaptor<RouteSecurity> security = ArgumentCaptor.forClass(RouteSecurity.class);
		verify(securities).save(security.capture());
		assertEquals("orders-list", security.getValue().getRouteName());
		assertEquals(AuthMode.API_KEY, security.getValue().getAuthMode());
		ArgumentCaptor<RequiredHeader> header = ArgumentCaptor.forClass(RequiredHeader.class);
		verify(headers).save(header.capture());
		assertEquals("X-Tenant", header.getValue().getHeaderName());
		assertEquals("orders-list", header.getValue().getRouteName());
	}

	@Test
	public void theGatewayIsAskedToReloadOnlyOnce() {
		service.importRoutes(request(OpenApiImportMode.PER_OPERATION));

		ArgumentCaptor<RouteChangedEvent> event = ArgumentCaptor.forClass(RouteChangedEvent.class);
		verify(publisher, times(1)).publishEvent(event.capture());
		assertEquals(RouteChangeType.CREATED, event.getValue().getChangeType());
	}

	@Test
	public void routesThatExistAreSkippedAndNothingIsPublishedWhenNothingIsCreated() {
		Route existing = new Route();
		existing.setName("orders");
		existing.setPath("/orders/v1/**");
		when(routes.findAll()).thenReturn(List.of(existing));

		OpenApiImportResultDto result = service.importRoutes(request(OpenApiImportMode.PER_API));

		// the path is the same: skipped, with the name of the route that exists
		assertTrue(result.createdRoutes().isEmpty());
		assertEquals(List.of("orders"), result.skippedRoutes());
		verify(publisher, never()).publishEvent(any());
	}

	@Test
	public void downloadsTheDocumentWhenAUrlIsGiven() {
		when(loader.load("http://orders:8080/v3/api-docs")).thenReturn(DOC);
		OpenApiImportRequestDto request = new OpenApiImportRequestDto("http://orders:8080/v3/api-docs", null, "/orders",
				OpenApiImportMode.PER_API, null, null, null, null);

		assertEquals(1, service.preview(request).newCount());
		verify(loader).load("http://orders:8080/v3/api-docs");
	}

	@Test
	public void aRouteThatNeedsJwtIsCreatedDisabledWithoutSecurity() {
		String jwt = DOC.replace("k: {type: apiKey, in: header, name: X-API-Key}", "k: {type: http, scheme: bearer}");

		OpenApiImportResultDto result = service.importRoutes(
				new OpenApiImportRequestDto(null, jwt, "/orders", OpenApiImportMode.PER_API, null, null, null, null));

		ArgumentCaptor<Route> route = ArgumentCaptor.forClass(Route.class);
		verify(routes).save(route.capture());
		assertEquals(false, route.getValue().isEnabled());
		assertEquals(0, result.securitiesCreated());
		verify(securities, never()).save(any());
	}

	@Test
	public void endpointsModeCreatesOneRouteWithItsEndpointsSecurityAndHeaders() {
		OpenApiImportResultDto result = service.importRoutes(new OpenApiImportRequestDto(null, DOC, "/orders",
				OpenApiImportMode.ENDPOINTS, null, null, null, null));

		assertEquals(List.of("orders"), result.createdRoutes());
		assertEquals(1, result.securitiesCreated());
		// only one of the two operations asks for X-Tenant, so the whole route does not require it
		assertEquals(0, result.headersCreated());
		ArgumentCaptor<Route> route = ArgumentCaptor.forClass(Route.class);
		verify(routes).save(route.capture());
		assertEquals("/orders", route.getValue().getPrefix());
		assertEquals("/orders/v1/orders", route.getValue().getPath());
		assertEquals("http://orders:8080", route.getValue().getUri());
		assertEquals(1, route.getValue().getStripPrefix());
		org.junit.jupiter.api.Assertions.assertNull(route.getValue().getMethods());
		ArgumentCaptor<List<RouteEndpointRequestDto>> endpoints = ArgumentCaptor.forClass(List.class);
		verify(routeEndpointService).replace(org.mockito.ArgumentMatchers.isNull(), eq("orders"), endpoints.capture());
		// GET asks for the key (the route's authentication); POST is public in the document: its own endpoint, no auth
		assertEquals(2, endpoints.getValue().size());
		assertEquals("/v1/orders", endpoints.getValue().get(0).path());
		assertEquals(List.of(com.juniverse.admin.gateway.enums.RouteMethod.GET), endpoints.getValue().get(0).methods());
		assertEquals(null, endpoints.getValue().get(0).authMode());
		assertEquals("/v1/orders", endpoints.getValue().get(1).path());
		assertEquals(List.of(com.juniverse.admin.gateway.enums.RouteMethod.POST), endpoints.getValue().get(1).methods());
		assertEquals(com.juniverse.admin.gateway.enums.AuthMode.NONE, endpoints.getValue().get(1).authMode());
		verify(publisher, times(1)).publishEvent(org.mockito.ArgumentMatchers.any(RouteChangedEvent.class));
	}

	@Test
	public void theOlderModesDoNotCreateEndpoints() {
		service.importRoutes(request(OpenApiImportMode.PER_OPERATION));

		verify(routeEndpointService, never()).replace(any(), any(), any());
	}
}
