package com.juniverse.admin.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.juniverse.admin.gateway.dto.CorsRuleDto;
import com.juniverse.admin.gateway.dto.CorsRuleRequestDto;
import com.juniverse.admin.gateway.enums.RouteMethod;
import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.model.CorsRule;
import com.juniverse.admin.gateway.repository.CorsRuleRepository;

/**
 * Tests for {@link CorsRuleServiceImpl}.
 */
public class CorsRuleServiceImplTest {

	private CorsRuleRepository repository;

	private RouteReferenceService routeReferenceService;

	private org.springframework.context.ApplicationEventPublisher eventPublisher;

	private CorsRuleServiceImpl service;

	@BeforeEach
	public void setUp() {
		repository = mock(CorsRuleRepository.class);
		routeReferenceService = mock(RouteReferenceService.class);
		eventPublisher = mock(org.springframework.context.ApplicationEventPublisher.class);
		service = new CorsRuleServiceImpl(repository, routeReferenceService, eventPublisher);
		when(repository.save(any(CorsRule.class))).thenAnswer(invocation -> {
			CorsRule rule = invocation.getArgument(0);
			rule.setId(4L);
			return rule;
		});
	}

	private CorsRuleRequestDto request(String route, List<String> origins) {
		return new CorsRuleRequestDto(route, origins, null, null, null, null, null, null);
	}

	@Test
	public void createsARuleWithDefaults() {
		CorsRuleDto created = service.create(request(" a ", List.of(" https://app.example.com ")));

		assertEquals("a", created.routeName());
		assertEquals(List.of("https://app.example.com"), created.allowedOrigins());
		assertEquals(List.of(RouteMethod.GET, RouteMethod.HEAD, RouteMethod.POST), created.allowedMethods());
		assertEquals(List.of("*"), created.allowedHeaders());
		assertEquals(List.of(), created.exposedHeaders());
		assertEquals(false, created.allowCredentials());
		assertEquals(3600, created.maxAgeSeconds());
		assertTrue(created.active());
		verify(routeReferenceService).requireExistingRoute("a");
	}

	@Test
	public void storesTheGivenLists() {
		CorsRuleDto created = service.create(new CorsRuleRequestDto("", List.of("https://a.com", "https://b.com", "https://a.com"),
				List.of(RouteMethod.GET, RouteMethod.DELETE), List.of("Authorization"), List.of("X-Correlation-Id"), true, 600, false));

		assertNull(created.routeName());
		assertEquals(List.of("https://a.com", "https://b.com"), created.allowedOrigins());
		assertEquals(List.of(RouteMethod.GET, RouteMethod.DELETE), created.allowedMethods());
		assertEquals(List.of("Authorization"), created.allowedHeaders());
		assertEquals(List.of("X-Correlation-Id"), created.exposedHeaders());
		assertTrue(created.allowCredentials());
		assertEquals(600, created.maxAgeSeconds());
		assertEquals(false, created.active());
	}

	@Test
	public void aRouteCanOnlyHaveOneRule() {
		when(repository.existsByRouteName("a")).thenReturn(true);

		ServicioException error = assertThrows(ServicioException.class,
				() -> service.create(request("a", List.of("*"))));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
	}

	@Test
	public void thereIsOnlyOneRuleForEveryRoute() {
		when(repository.existsByRouteNameIsNull()).thenReturn(true);

		ServicioException error = assertThrows(ServicioException.class, () -> service.create(request(null, List.of("*"))));

		assertEquals(HttpStatus.CONFLICT, error.getStatus());
	}

	@Test
	public void updatingKeepsItsOwnScopeFree() {
		CorsRule existing = new CorsRule();
		existing.setId(4L);
		existing.setRouteName("a");
		existing.setAllowedOrigins("*");
		existing.setAllowedMethods("GET");
		existing.setAllowedHeaders("*");
		when(repository.findById(4L)).thenReturn(Optional.of(existing));
		when(repository.existsByRouteNameAndIdNot("a", 4L)).thenReturn(false);

		CorsRuleDto updated = service.update(4L, request("a", List.of("https://x.com")));

		assertEquals(List.of("https://x.com"), updated.allowedOrigins());
	}

	@Test
	public void missingRuleAnswers404() {
		when(repository.findById(9L)).thenReturn(Optional.empty());

		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServicioException.class, () -> service.findById(9L)).getStatus());
		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServicioException.class, () -> service.delete(9L)).getStatus());
	}

	private com.juniverse.admin.gateway.event.RouteChangedEvent publishedEvent() {
		org.mockito.ArgumentCaptor<com.juniverse.admin.gateway.event.RouteChangedEvent> captor = org.mockito.ArgumentCaptor
				.forClass(com.juniverse.admin.gateway.event.RouteChangedEvent.class);
		verify(eventPublisher).publishEvent(captor.capture());
		return captor.getValue();
	}

	@Test
	public void everyChangeAsksTheGatewayToReloadItsRoutes() {
		service.create(request("a", List.of("*")));
		assertEquals(com.juniverse.admin.gateway.enums.RouteChangeType.CREATED, publishedEvent().getChangeType());
		assertNull(publishedEvent().getRouteId());

		CorsRule existing = new CorsRule();
		existing.setId(4L);
		existing.setRouteName("a");
		existing.setAllowedOrigins("*");
		existing.setAllowedMethods("GET");
		existing.setAllowedHeaders("*");
		when(repository.findById(4L)).thenReturn(Optional.of(existing));
		org.mockito.Mockito.reset(eventPublisher);

		service.update(4L, request("a", List.of("https://x.com")));
		assertEquals(com.juniverse.admin.gateway.enums.RouteChangeType.UPDATED, publishedEvent().getChangeType());

		org.mockito.Mockito.reset(eventPublisher);
		service.delete(4L);
		assertEquals(com.juniverse.admin.gateway.enums.RouteChangeType.DELETED, publishedEvent().getChangeType());
	}

	@Test
	public void aRejectedChangePublishesNothing() {
		when(repository.existsByRouteName("a")).thenReturn(true);

		assertThrows(ServicioException.class, () -> service.create(request("a", List.of("*"))));

		org.mockito.Mockito.verifyNoInteractions(eventPublisher);
	}
}
