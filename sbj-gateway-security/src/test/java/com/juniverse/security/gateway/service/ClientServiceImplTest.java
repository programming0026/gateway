package com.juniverse.security.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.juniverse.security.gateway.dto.ClientCreatedDto;
import com.juniverse.security.gateway.dto.ClientDto;
import com.juniverse.security.gateway.dto.ClientRequestDto;
import com.juniverse.security.gateway.dto.ClientUpdateDto;
import com.juniverse.security.gateway.exception.ServicioException;
import com.juniverse.security.gateway.model.ClientApplication;
import com.juniverse.security.gateway.repository.ApiKeyRepository;
import com.juniverse.security.gateway.repository.ClientApiKeyRepository;
import com.juniverse.security.gateway.repository.ClientApplicationRepository;

/**
 * Unit tests for {@link ClientServiceImpl}.
 */
public class ClientServiceImplTest {

	private ClientApplicationRepository clientRepository;

	private ApiKeyRepository apiKeyRepository;

	private ClientApiKeyRepository clientApiKeyRepository;

	private RouteReferenceService routeReferenceService;

	private final PasswordEncoder passwordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

	private ClientServiceImpl service;

	@BeforeEach
	public void setUp() {
		clientRepository = mock(ClientApplicationRepository.class);
		apiKeyRepository = mock(ApiKeyRepository.class);
		clientApiKeyRepository = mock(ClientApiKeyRepository.class);
		routeReferenceService = mock(RouteReferenceService.class);
		service = new ClientServiceImpl(clientRepository, apiKeyRepository, clientApiKeyRepository,
				routeReferenceService, passwordEncoder, Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));
		when(clientRepository.save(any(ClientApplication.class))).thenAnswer(invocation -> {
			ClientApplication client = invocation.getArgument(0);
			if (client.getId() == null) {
				client.setId(4L);
			}
			return client;
		});
	}

	private static ClientApplication stored(boolean active, String... routes) {
		ClientApplication client = new ClientApplication();
		client.setId(4L);
		client.setClientId("billing");
		client.setClientName("Billing");
		client.setSecretHash("{bcrypt}old");
		client.setActive(active);
		client.setRoutes(new java.util.HashSet<>(List.of(routes)));
		return client;
	}

	@Test
	public void registersAClientAndReturnsItsSecretOnlyOnce() {
		ClientCreatedDto created = service.create(
				new ClientRequestDto(" billing ", " Billing ", Set.of(" b ", "a"), null, null));

		ArgumentCaptor<ClientApplication> captor = ArgumentCaptor.forClass(ClientApplication.class);
		verify(clientRepository).save(captor.capture());
		ClientApplication saved = captor.getValue();
		assertEquals("billing", created.client().clientId());
		assertEquals(List.of("a", "b"), created.client().routes());
		assertEquals(3600, created.client().accessTokenTtlSeconds());
		assertTrue(created.client().active());
		// Only the encoded secret is stored, and it matches the one returned
		assertNotEquals(created.clientSecret(), saved.getSecretHash());
		assertTrue(passwordEncoder.matches(created.clientSecret(), saved.getSecretHash()));
		assertFalse(created.toString().contains(created.clientSecret()));
		verify(routeReferenceService).requireExistingRoutes(Set.of("a", "b"));
	}

	@Test
	public void refusesADuplicatedClientId() {
		when(clientRepository.existsByClientId("billing")).thenReturn(true);

		ServicioException ex = assertThrows(ServicioException.class,
				() -> service.create(new ClientRequestDto("billing", "Billing", Set.of("a"), null, null)));

		assertEquals(HttpStatus.CONFLICT, ex.getStatus());
		verify(clientRepository, never()).save(any());
	}

	@Test
	public void refusesRoutesThatDoNotExist() {
		doThrow(ServicioException.badRequest("missing")).when(routeReferenceService).requireExistingRoutes(anyCollection());

		assertThrows(ServicioException.class,
				() -> service.create(new ClientRequestDto("billing", "Billing", Set.of("ghost"), null, null)));
		verify(clientRepository, never()).save(any());
	}

	@Test
	public void updatingAnActiveClientDeactivatesTheKeysOfTheRemovedRoutes() {
		when(clientRepository.findByClientId("billing")).thenReturn(Optional.of(stored(true, "a", "b")));

		ClientDto updated = service.update("billing", new ClientUpdateDto("Billing 2", Set.of("a"), 900, null));

		assertEquals(List.of("a"), updated.routes());
		assertEquals(900, updated.accessTokenTtlSeconds());
		verify(apiKeyRepository).deactivateOutsideRoutes(eq(4L), eq(Set.of("a")), any());
		verify(apiKeyRepository, never()).deactivateAllOfClient(any(), any());
	}

	@Test
	public void deactivatingAClientDeactivatesAllItsKeys() {
		when(clientRepository.findByClientId("billing")).thenReturn(Optional.of(stored(true, "a")));

		ClientDto updated = service.update("billing", new ClientUpdateDto("Billing", Set.of("a"), null, false));

		assertFalse(updated.active());
		verify(apiKeyRepository).deactivateAllOfClient(eq(4L), any());
		verify(apiKeyRepository, never()).deactivateOutsideRoutes(any(), anyCollection(), any());
	}

	@Test
	public void rotatingTheSecretInvalidatesTheOldOne() {
		ClientApplication client = stored(true, "a");
		client.setSecretHash(passwordEncoder.encode("old-secret"));
		when(clientRepository.findByClientId("billing")).thenReturn(Optional.of(client));

		String rotated = service.rotateSecret("billing").clientSecret();

		assertNotEquals("old-secret", rotated);
		assertTrue(passwordEncoder.matches(rotated, client.getSecretHash()));
		assertFalse(passwordEncoder.matches("old-secret", client.getSecretHash()));
	}

	@Test
	public void deletingAClientDeletesItsApiKeys() {
		ClientApplication client = stored(true, "a");
		when(clientRepository.findByClientId("billing")).thenReturn(Optional.of(client));
		when(clientApiKeyRepository.findApiKeyIdsByClientPk(4L)).thenReturn(List.of(10L, 11L));

		service.delete("billing");

		verify(apiKeyRepository).deleteAllById(List.of(10L, 11L));
		verify(clientRepository).delete(client);
	}

	@Test
	public void unknownClientIsA404() {
		when(clientRepository.findByClientId("ghost")).thenReturn(Optional.empty());

		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServicioException.class, () -> service.findByClientId("ghost")).getStatus());
		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServicioException.class, () -> service.rotateSecret("ghost")).getStatus());
		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServicioException.class, () -> service.delete("ghost")).getStatus());
	}

	@Test
	public void listsTheApiKeysOfAClientEvenIfItIsInactive() {
		ClientApplication client = stored(false, "a");
		when(clientRepository.findByClientId("billing")).thenReturn(Optional.of(client));
		com.juniverse.security.gateway.model.ApiKey key = new com.juniverse.security.gateway.model.ApiKey();
		key.setId(10L);
		key.setRouteName("a");
		key.setKeyHash("must-not-leak");
		when(apiKeyRepository.findByClient(eq(4L), any())).thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(key)));

		var page = service.findApiKeys("billing", 0, 20);

		assertEquals(1, page.content().size());
		assertEquals(10L, page.content().get(0).id());
		assertFalse(page.content().toString().contains("must-not-leak"));
	}

	@Test
	public void anAdministratorRevokesOnlyTheKeysOfThatClient() {
		when(clientRepository.findByClientId("billing")).thenReturn(Optional.of(stored(true, "a")));
		com.juniverse.security.gateway.model.ClientApiKey ownership = new com.juniverse.security.gateway.model.ClientApiKey();
		ownership.setApiKeyId(10L);
		when(clientApiKeyRepository.findByApiKeyIdAndClientPk(10L, 4L)).thenReturn(Optional.of(ownership));
		when(clientApiKeyRepository.findByApiKeyIdAndClientPk(99L, 4L)).thenReturn(Optional.empty());

		service.revokeApiKey("billing", 10L);

		verify(apiKeyRepository).deleteById(10L);
		verify(clientApiKeyRepository).delete(ownership);
		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServicioException.class, () -> service.revokeApiKey("billing", 99L)).getStatus());
	}

}
