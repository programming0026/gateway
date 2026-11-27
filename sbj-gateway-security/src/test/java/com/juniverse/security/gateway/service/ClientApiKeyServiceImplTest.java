package com.juniverse.security.gateway.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import com.juniverse.security.gateway.dto.ApiKeyCreatedDto;
import com.juniverse.security.gateway.dto.ApiKeyRequestDto;
import com.juniverse.security.gateway.exception.ServicioException;
import com.juniverse.security.gateway.model.ApiKey;
import com.juniverse.security.gateway.model.ClientApiKey;
import com.juniverse.security.gateway.model.ClientApplication;
import com.juniverse.security.gateway.repository.ApiKeyRepository;
import com.juniverse.security.gateway.repository.ClientApiKeyRepository;
import com.juniverse.security.gateway.repository.ClientApplicationRepository;
import com.juniverse.security.gateway.util.Constants;
import com.juniverse.security.gateway.util.HashUtils;

/**
 * Unit tests for {@link ClientApiKeyServiceImpl}.
 */
public class ClientApiKeyServiceImplTest {

	private ClientApplicationRepository clientRepository;

	private ApiKeyRepository apiKeyRepository;

	private ClientApiKeyRepository clientApiKeyRepository;

	private RouteReferenceService routeReferenceService;

	private ClientApiKeyServiceImpl service;

	@BeforeEach
	public void setUp() {
		clientRepository = mock(ClientApplicationRepository.class);
		apiKeyRepository = mock(ApiKeyRepository.class);
		clientApiKeyRepository = mock(ClientApiKeyRepository.class);
		routeReferenceService = mock(RouteReferenceService.class);
		service = new ClientApiKeyServiceImpl(clientRepository, apiKeyRepository, clientApiKeyRepository,
				routeReferenceService, 2);

		ClientApplication client = new ClientApplication();
		client.setId(4L);
		client.setClientId("billing");
		client.setRoutes(new HashSet<>(List.of("payments")));
		when(clientRepository.findByClientIdAndActiveTrue("billing")).thenReturn(Optional.of(client));
		when(apiKeyRepository.save(any(ApiKey.class))).thenAnswer(invocation -> {
			ApiKey apiKey = invocation.getArgument(0);
			apiKey.setId(20L);
			return apiKey;
		});
	}

	@Test
	public void generatesAKeyStoringOnlyItsHashAndTheOwnership() {
		Instant expiration = Instant.parse("2030-01-01T00:00:00Z");

		ApiKeyCreatedDto created = service.create("billing", new ApiKeyRequestDto(" payments ", expiration));

		ArgumentCaptor<ApiKey> keyCaptor = ArgumentCaptor.forClass(ApiKey.class);
		verify(apiKeyRepository).save(keyCaptor.capture());
		ApiKey stored = keyCaptor.getValue();
		assertTrue(created.apiKey().startsWith(Constants.API_KEY_PREFIX));
		// The gateway looks a key up by the SHA-256 hash of the X-API-Key header value
		assertEquals(HashUtils.sha256Hex(created.apiKey()), stored.getKeyHash());
		assertNotEquals(created.apiKey(), stored.getKeyHash());
		assertEquals("payments", stored.getRouteName());
		assertEquals(LocalDateTime.of(2030, 1, 1, 0, 0), stored.getExpirationDatetime());
		assertTrue(stored.isActive());
		assertEquals(20L, created.key().id());

		ArgumentCaptor<ClientApiKey> ownership = ArgumentCaptor.forClass(ClientApiKey.class);
		verify(clientApiKeyRepository).save(ownership.capture());
		assertEquals(4L, ownership.getValue().getClientPk());
		assertEquals(20L, ownership.getValue().getApiKeyId());
		assertTrue(!created.toString().contains(created.apiKey()));
	}

	@Test
	public void everyKeyIsDifferent() {
		String first = service.create("billing", new ApiKeyRequestDto("payments", null)).apiKey();
		String second = service.create("billing", new ApiKeyRequestDto("payments", null)).apiKey();

		assertNotEquals(first, second);
	}

	@Test
	public void aClientCannotGenerateKeysForARouteItDoesNotHave() {
		ServicioException ex = assertThrows(ServicioException.class,
				() -> service.create("billing", new ApiKeyRequestDto("orders", null)));

		assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
		verify(apiKeyRepository, never()).save(any());
	}

	@Test
	public void aClientThatIsNotActiveAnyMoreCannotGenerateKeys() {
		when(clientRepository.findByClientIdAndActiveTrue("ghost")).thenReturn(Optional.empty());

		ServicioException ex = assertThrows(ServicioException.class,
				() -> service.create("ghost", new ApiKeyRequestDto("payments", null)));

		assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
		assertEquals(Constants.CLIENT_NOT_ACTIVE_MESSAGE, ex.getMessage());
	}

	@Test
	public void doesNotGenerateAKeyForARouteThatWasDeleted() {
		doThrow(ServicioException.badRequest("missing")).when(routeReferenceService).requireExistingRoutes(any());

		assertThrows(ServicioException.class, () -> service.create("billing", new ApiKeyRequestDto("payments", null)));
		verify(apiKeyRepository, never()).save(any());
	}

	@Test
	public void enforcesTheMaximumNumberOfKeys() {
		when(clientApiKeyRepository.countByClientPk(4L)).thenReturn(2L);

		ServicioException ex = assertThrows(ServicioException.class,
				() -> service.create("billing", new ApiKeyRequestDto("payments", null)));

		assertEquals(HttpStatus.CONFLICT, ex.getStatus());
	}

	@Test
	public void revokesOnlyTheKeysOfTheClient() {
		ClientApiKey ownership = new ClientApiKey();
		ownership.setClientPk(4L);
		ownership.setApiKeyId(20L);
		when(clientApiKeyRepository.findByApiKeyIdAndClientPk(20L, 4L)).thenReturn(Optional.of(ownership));
		when(clientApiKeyRepository.findByApiKeyIdAndClientPk(99L, 4L)).thenReturn(Optional.empty());

		service.delete("billing", 20L);

		verify(apiKeyRepository).deleteById(20L);
		verify(clientApiKeyRepository).delete(ownership);
		// A key that belongs to another client looks like a key that does not exist
		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ServicioException.class, () -> service.delete("billing", 99L)).getStatus());
	}

}
