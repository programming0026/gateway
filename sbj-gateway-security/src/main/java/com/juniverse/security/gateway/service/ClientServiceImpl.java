package com.juniverse.security.gateway.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.juniverse.security.gateway.dto.ApiKeyDto;
import com.juniverse.security.gateway.dto.ClientCreatedDto;
import com.juniverse.security.gateway.dto.ClientDto;
import com.juniverse.security.gateway.dto.ClientRequestDto;
import com.juniverse.security.gateway.dto.ClientSecretDto;
import com.juniverse.security.gateway.dto.ClientUpdateDto;
import com.juniverse.security.gateway.dto.PageDto;
import com.juniverse.security.gateway.exception.ServicioException;
import com.juniverse.security.gateway.model.ClientApiKey;
import com.juniverse.security.gateway.model.ClientApplication;
import com.juniverse.security.gateway.repository.ApiKeyRepository;
import com.juniverse.security.gateway.repository.ClientApiKeyRepository;
import com.juniverse.security.gateway.repository.ClientApplicationRepository;
import com.juniverse.security.gateway.util.ApiKeyMapper;
import com.juniverse.security.gateway.util.Constants;
import com.juniverse.security.gateway.util.PageUtils;
import com.juniverse.security.gateway.util.SecretGenerator;
import com.juniverse.security.gateway.util.TimeUtils;

import lombok.RequiredArgsConstructor;

/**
 * Default {@link ClientService}. The secret is generated here, stored only as a hash and returned
 * a single time. The API keys of a client are tied to its state: deactivating the client, or
 * taking a route away from it, deactivates the affected keys at once (the gateway checks the keys
 * on every request), and deleting the client deletes them.
 *
 * @author Java Universe
 */
@Service
@RequiredArgsConstructor
public class ClientServiceImpl implements ClientService {

	/** The client repository. */
	private final ClientApplicationRepository clientRepository;

	/** The API key repository. */
	private final ApiKeyRepository apiKeyRepository;

	/** The API key ownership repository. */
	private final ClientApiKeyRepository clientApiKeyRepository;

	/** The route reference service. */
	private final RouteReferenceService routeReferenceService;

	/** The password encoder used for the client secrets. */
	private final PasswordEncoder passwordEncoder;

	/** The clock. */
	private final Clock clock;

	/**
	 * Finds a page of clients.
	 *
	 * @param page the zero based page number
	 * @param size the page size
	 * @return the page
	 */
	@Override
	@Transactional(readOnly = true)
	public PageDto<ClientDto> findAll(int page, int size) {
		return PageUtils.toDto(clientRepository.findAll(PageUtils.pageable(page, size)), this::toDto);
	}

	/**
	 * Finds a client.
	 *
	 * @param clientId the client id
	 * @return the client
	 */
	@Override
	@Transactional(readOnly = true)
	public ClientDto findByClientId(String clientId) {
		return toDto(find(clientId));
	}

	/**
	 * Registers a client.
	 *
	 * @param request the data of the client
	 * @return the client and its secret
	 */
	@Override
	@Transactional
	public ClientCreatedDto create(ClientRequestDto request) {
		String clientId = request.clientId().trim();
		if (clientRepository.existsByClientId(clientId)) {
			throw ServicioException.conflict(String.format(Constants.CLIENT_EXISTS_FORMAT, clientId));
		}
		Set<String> routes = normalize(request.routes());
		routeReferenceService.requireExistingRoutes(routes);

		String secret = SecretGenerator.generate();
		ClientApplication client = new ClientApplication();
		client.setClientId(clientId);
		client.setClientName(request.clientName().trim());
		client.setSecretHash(passwordEncoder.encode(secret));
		client.setRoutes(routes);
		if (request.accessTokenTtlSeconds() != null) {
			client.setAccessTokenTtlSeconds(request.accessTokenTtlSeconds());
		}
		if (request.active() != null) {
			client.setActive(request.active());
		}
		return new ClientCreatedDto(toDto(clientRepository.save(client)), secret);
	}

	/**
	 * Updates a client.
	 *
	 * @param clientId the client id
	 * @param request  the new data
	 * @return the updated client
	 */
	@Override
	@Transactional
	public ClientDto update(String clientId, ClientUpdateDto request) {
		ClientApplication client = find(clientId);
		Set<String> routes = normalize(request.routes());
		routeReferenceService.requireExistingRoutes(routes);

		client.setClientName(request.clientName().trim());
		client.setRoutes(routes);
		if (request.accessTokenTtlSeconds() != null) {
			client.setAccessTokenTtlSeconds(request.accessTokenTtlSeconds());
		}
		if (request.active() != null) {
			client.setActive(request.active());
		}
		ClientApplication saved = clientRepository.save(client);

		LocalDateTime now = TimeUtils.now(clock);
		if (!saved.isActive()) {
			apiKeyRepository.deactivateAllOfClient(saved.getId(), now);
		} else {
			apiKeyRepository.deactivateOutsideRoutes(saved.getId(), routes, now);
		}
		return toDto(saved);
	}

	/**
	 * Generates a new secret for a client.
	 *
	 * @param clientId the client id
	 * @return the new secret
	 */
	@Override
	@Transactional
	public ClientSecretDto rotateSecret(String clientId) {
		ClientApplication client = find(clientId);
		String secret = SecretGenerator.generate();
		client.setSecretHash(passwordEncoder.encode(secret));
		clientRepository.save(client);
		return new ClientSecretDto(client.getClientId(), secret);
	}

	/**
	 * Deletes a client and its API keys.
	 *
	 * @param clientId the client id
	 */
	@Override
	@Transactional
	public void delete(String clientId) {
		ClientApplication client = find(clientId);
		// The ownership rows go away with the client (ON DELETE CASCADE); the keys themselves must be deleted
		apiKeyRepository.deleteAllById(clientApiKeyRepository.findApiKeyIdsByClientPk(client.getId()));
		clientRepository.delete(client);
	}

	/**
	 * Finds a page of the API keys generated by a client.
	 *
	 * @param clientId the client id
	 * @param page     the zero based page number
	 * @param size     the page size
	 * @return the page
	 */
	@Override
	@Transactional(readOnly = true)
	public PageDto<ApiKeyDto> findApiKeys(String clientId, int page, int size) {
		ClientApplication client = find(clientId);
		return PageUtils.toDto(apiKeyRepository.findByClient(client.getId(), PageUtils.pageable(page, size)),
				ApiKeyMapper::toDto);
	}

	/**
	 * Revokes an API key generated by a client.
	 *
	 * @param clientId the client id
	 * @param apiKeyId the id of the key
	 */
	@Override
	@Transactional
	public void revokeApiKey(String clientId, Long apiKeyId) {
		ClientApplication client = find(clientId);
		ClientApiKey ownership = clientApiKeyRepository.findByApiKeyIdAndClientPk(apiKeyId, client.getId())
				.orElseThrow(() -> ServicioException.notFound(Constants.API_KEY_LABEL, apiKeyId));
		apiKeyRepository.deleteById(ownership.getApiKeyId());
		clientApiKeyRepository.delete(ownership);
	}

	/**
	 * Finds a client or fails with a 404.
	 *
	 * @param clientId the client id
	 * @return the client
	 */
	private ClientApplication find(String clientId) {
		return clientRepository.findByClientId(clientId)
				.orElseThrow(() -> ServicioException.notFound(Constants.CLIENT_LABEL, clientId));
	}

	/**
	 * Trims the route names and removes the duplicates.
	 *
	 * @param routes the route names
	 * @return the normalized set
	 */
	private Set<String> normalize(Collection<String> routes) {
		return routes.stream().map(String::trim).collect(Collectors.toCollection(TreeSet::new));
	}

	/**
	 * Converts the entity into a DTO. The secret is never included.
	 *
	 * @param client the entity
	 * @return the DTO
	 */
	private ClientDto toDto(ClientApplication client) {
		return new ClientDto(client.getClientId(), client.getClientName(), client.getRoutes().stream().sorted().toList(),
				client.getAccessTokenTtlSeconds(), client.isActive(), TimeUtils.toInstant(client.getCreationDatetime()),
				TimeUtils.toInstant(client.getModificationDatetime()));
	}

}
