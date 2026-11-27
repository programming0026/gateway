package com.juniverse.security.gateway.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.juniverse.security.gateway.dto.ApiKeyCreatedDto;
import com.juniverse.security.gateway.dto.ApiKeyDto;
import com.juniverse.security.gateway.dto.ApiKeyRequestDto;
import com.juniverse.security.gateway.dto.PageDto;
import com.juniverse.security.gateway.exception.ServicioException;
import com.juniverse.security.gateway.model.ApiKey;
import com.juniverse.security.gateway.model.ClientApiKey;
import com.juniverse.security.gateway.model.ClientApplication;
import com.juniverse.security.gateway.repository.ApiKeyRepository;
import com.juniverse.security.gateway.repository.ClientApiKeyRepository;
import com.juniverse.security.gateway.repository.ClientApplicationRepository;
import com.juniverse.security.gateway.util.ApiKeyGenerator;
import com.juniverse.security.gateway.util.ApiKeyMapper;
import com.juniverse.security.gateway.util.Constants;
import com.juniverse.security.gateway.util.HashUtils;
import com.juniverse.security.gateway.util.PageUtils;
import com.juniverse.security.gateway.util.TimeUtils;

/**
 * Default {@link ClientApiKeyService}. The authorization is checked against the database, not against
 * the claims of the access token: a client that was deactivated, or that lost a route, cannot
 * create keys with a token that is still valid.
 *
 * @author Java Universe
 */
@Service
public class ClientApiKeyServiceImpl implements ClientApiKeyService {

	/** The client repository. */
	private final ClientApplicationRepository clientRepository;

	/** The API key repository. */
	private final ApiKeyRepository apiKeyRepository;

	/** The API key ownership repository. */
	private final ClientApiKeyRepository clientApiKeyRepository;

	/** The route reference service. */
	private final RouteReferenceService routeReferenceService;

	/** The maximum number of API keys of a client. */
	private final int maxKeysPerClient;

	/**
	 * Instantiates a new client API key service.
	 *
	 * @param clientRepository       the client repository
	 * @param apiKeyRepository       the API key repository
	 * @param clientApiKeyRepository the ownership repository
	 * @param routeReferenceService  the route reference service
	 * @param maxKeysPerClient       the maximum number of API keys of a client
	 */
	public ClientApiKeyServiceImpl(ClientApplicationRepository clientRepository, ApiKeyRepository apiKeyRepository,
			ClientApiKeyRepository clientApiKeyRepository, RouteReferenceService routeReferenceService,
			@Value("${security.api-keys.max-per-client:50}") int maxKeysPerClient) {
		this.clientRepository = clientRepository;
		this.apiKeyRepository = apiKeyRepository;
		this.clientApiKeyRepository = clientApiKeyRepository;
		this.routeReferenceService = routeReferenceService;
		this.maxKeysPerClient = maxKeysPerClient;
	}

	/**
	 * Generates an API key for a route of the client.
	 *
	 * @param clientId the client id
	 * @param request  the data of the key
	 * @return the key, including its value
	 */
	@Override
	@Transactional
	public ApiKeyCreatedDto create(String clientId, ApiKeyRequestDto request) {
		ClientApplication client = activeClient(clientId);
		String routeName = request.routeName().trim();
		if (!client.getRoutes().contains(routeName)) {
			throw ServicioException.forbidden(String.format(Constants.ROUTE_NOT_ALLOWED_FORMAT, routeName));
		}
		routeReferenceService.requireExistingRoutes(List.of(routeName));
		if (clientApiKeyRepository.countByClientPk(client.getId()) >= maxKeysPerClient) {
			throw ServicioException.conflict(String.format(Constants.API_KEY_LIMIT_FORMAT, maxKeysPerClient));
		}

		String rawKey = ApiKeyGenerator.generate();
		ApiKey apiKey = new ApiKey();
		apiKey.setRouteName(routeName);
		apiKey.setKeyHash(HashUtils.sha256Hex(rawKey));
		apiKey.setExpirationDatetime(TimeUtils.toLocalDateTime(request.expirationDatetime()));
		ApiKey saved = apiKeyRepository.save(apiKey);

		ClientApiKey ownership = new ClientApiKey();
		ownership.setClientPk(client.getId());
		ownership.setApiKeyId(saved.getId());
		clientApiKeyRepository.save(ownership);

		return new ApiKeyCreatedDto(rawKey, ApiKeyMapper.toDto(saved));
	}

	/**
	 * Finds a page of the API keys of the client.
	 *
	 * @param clientId the client id
	 * @param page     the zero based page number
	 * @param size     the page size
	 * @return the page
	 */
	@Override
	@Transactional(readOnly = true)
	public PageDto<ApiKeyDto> findAll(String clientId, int page, int size) {
		ClientApplication client = activeClient(clientId);
		return PageUtils.toDto(apiKeyRepository.findByClient(client.getId(), PageUtils.pageable(page, size)),
				ApiKeyMapper::toDto);
	}

	/**
	 * Revokes an API key of the client.
	 *
	 * @param clientId the client id
	 * @param id       the id of the key
	 */
	@Override
	@Transactional
	public void delete(String clientId, Long id) {
		ClientApplication client = activeClient(clientId);
		ClientApiKey ownership = clientApiKeyRepository.findByApiKeyIdAndClientPk(id, client.getId())
				.orElseThrow(() -> ServicioException.notFound(Constants.API_KEY_LABEL, id));
		apiKeyRepository.deleteById(ownership.getApiKeyId());
		clientApiKeyRepository.delete(ownership);
	}

	/**
	 * Finds the client of the token, which must still be active.
	 *
	 * @param clientId the client id
	 * @return the client
	 */
	private ClientApplication activeClient(String clientId) {
		return clientRepository.findByClientIdAndActiveTrue(clientId)
				.orElseThrow(() -> ServicioException.forbidden(Constants.CLIENT_NOT_ACTIVE_MESSAGE));
	}

}
