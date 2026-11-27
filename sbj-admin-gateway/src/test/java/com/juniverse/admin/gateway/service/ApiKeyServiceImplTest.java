package com.juniverse.admin.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import com.juniverse.admin.gateway.dto.ApiKeyCreatedDto;
import com.juniverse.admin.gateway.dto.ApiKeyDto;
import com.juniverse.admin.gateway.dto.ApiKeyRequestDto;
import com.juniverse.admin.gateway.dto.ApiKeyUpdateDto;
import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.model.ApiKey;
import com.juniverse.admin.gateway.repository.ApiKeyRepository;
import com.juniverse.admin.gateway.util.HashUtils;

/**
 * Unit tests for {@link ApiKeyServiceImpl}.
 */
public class ApiKeyServiceImplTest {

	private ApiKeyRepository repository;

	private RouteReferenceService routeReferenceService;

	private ApiKeyServiceImpl service;

	@BeforeEach
	public void setUp() {
		repository = mock(ApiKeyRepository.class);
		routeReferenceService = mock(RouteReferenceService.class);
		service = new ApiKeyServiceImpl(repository, routeReferenceService);
		when(repository.save(any(ApiKey.class))).thenAnswer(invocation -> {
			ApiKey apiKey = invocation.getArgument(0);
			if (apiKey.getId() == null) {
				apiKey.setId(7L);
			}
			return apiKey;
		});
	}

	@Test
	public void createsAKeyStoringOnlyItsHash() {
		Instant expiration = Instant.parse("2030-01-01T00:00:00Z");

		ApiKeyCreatedDto created = service.create(new ApiKeyRequestDto(" a ", expiration, null));

		ArgumentCaptor<ApiKey> captor = ArgumentCaptor.forClass(ApiKey.class);
		verify(repository).save(captor.capture());
		ApiKey stored = captor.getValue();
		assertTrue(created.apiKey().startsWith("sbj_"));
		assertEquals(HashUtils.sha256Hex(created.apiKey()), stored.getKeyHash());
		assertNotEquals(created.apiKey(), stored.getKeyHash());
		assertEquals("a", stored.getRouteName());
		assertEquals(LocalDateTime.of(2030, 1, 1, 0, 0), stored.getExpirationDatetime());
		assertTrue(stored.isActive());
		assertEquals(7L, created.id());
		verify(routeReferenceService).requireExistingRoute("a");
	}

	@Test
	public void everyKeyIsDifferent() {
		String first = service.create(new ApiKeyRequestDto("a", null, null)).apiKey();
		String second = service.create(new ApiKeyRequestDto("a", null, null)).apiKey();

		assertNotEquals(first, second);
	}

	@Test
	public void createdKeyIsNotExposedInItsTextRepresentation() {
		ApiKeyCreatedDto created = service.create(new ApiKeyRequestDto("a", null, null));

		assertTrue(created.toString().indexOf(created.apiKey()) < 0);
	}

	@Test
	public void doesNotCreateAKeyForAnUnknownRoute() {
		doThrow(ServicioException.badRequest("no route")).when(routeReferenceService).requireExistingRoute("x");

		assertThrows(ServicioException.class, () -> service.create(new ApiKeyRequestDto("x", null, null)));
		verify(repository, org.mockito.Mockito.never()).save(any());
	}

	@Test
	public void updatesTheExpirationAndTheActiveFlagButNotTheHash() {
		ApiKey apiKey = new ApiKey();
		apiKey.setId(7L);
		apiKey.setRouteName("a");
		apiKey.setKeyHash("hash");
		apiKey.setActive(true);
		when(repository.findById(7L)).thenReturn(Optional.of(apiKey));

		ApiKeyDto updated = service.update(7L, new ApiKeyUpdateDto(null, false));

		assertFalse(updated.active());
		assertNull(updated.expirationDatetime());
		assertEquals("hash", apiKey.getKeyHash());
		assertEquals("a", updated.routeName());
	}

	@Test
	public void updateKeepsTheActiveFlagWhenOmitted() {
		ApiKey apiKey = new ApiKey();
		apiKey.setId(7L);
		apiKey.setActive(false);
		when(repository.findById(7L)).thenReturn(Optional.of(apiKey));

		ApiKeyDto updated = service.update(7L, new ApiKeyUpdateDto(Instant.parse("2020-01-01T00:00:00Z"), null));

		assertFalse(updated.active());
		assertEquals(LocalDateTime.of(2020, 1, 1, 0, 0).toInstant(ZoneOffset.UTC), updated.expirationDatetime());
	}

	@Test
	public void deletesAKey() {
		ApiKey apiKey = new ApiKey();
		apiKey.setId(7L);
		when(repository.findById(7L)).thenReturn(Optional.of(apiKey));

		service.delete(7L);

		verify(repository).delete(apiKey);
	}

	@Test
	public void missingKeyIsA404() {
		when(repository.findById(99L)).thenReturn(Optional.empty());

		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServicioException.class, () -> service.findById(99L)).getStatus());
		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServicioException.class,
				() -> service.update(99L, new ApiKeyUpdateDto(null, null))).getStatus());
		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServicioException.class, () -> service.delete(99L)).getStatus());
	}

}
