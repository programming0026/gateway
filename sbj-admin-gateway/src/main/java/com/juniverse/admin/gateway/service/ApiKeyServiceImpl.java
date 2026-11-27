package com.juniverse.admin.gateway.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.juniverse.admin.gateway.dto.ApiKeyCreatedDto;
import com.juniverse.admin.gateway.dto.ApiKeyDto;
import com.juniverse.admin.gateway.dto.ApiKeyRequestDto;
import com.juniverse.admin.gateway.dto.ApiKeyUpdateDto;
import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.model.ApiKey;
import com.juniverse.admin.gateway.repository.ApiKeyRepository;
import com.juniverse.admin.gateway.util.ApiKeyGenerator;
import com.juniverse.admin.gateway.util.Constants;
import com.juniverse.admin.gateway.util.HashUtils;
import com.juniverse.admin.gateway.util.PageUtils;
import com.juniverse.admin.gateway.util.TimeUtils;

import lombok.RequiredArgsConstructor;

/**
 * Default {@link ApiKeyService}. The key is generated here, only its SHA-256
 * hash is stored (the same hash the gateway computes from the
 * {@code X-API-Key} header) and the value is returned a single time. The
 * gateway looks keys up on every request, so changes apply immediately.
 *
 * @author Java Universe
 */
@Service
@RequiredArgsConstructor
public class ApiKeyServiceImpl implements ApiKeyService {

	/** The API key repository. */
	private final ApiKeyRepository apiKeyRepository;

	/** The route reference service. */
	private final RouteReferenceService routeReferenceService;

	/**
	 * Finds a page of API keys.
	 *
	 * @param routeName the route to filter by
	 * @param page      the zero based page number
	 * @param size      the page size
	 * @return the page
	 */
	@Override
	@Transactional(readOnly = true)
	public PageDto<ApiKeyDto> findAll(String routeName, int page, int size) {
		Pageable pageable = PageUtils.pageable(page, size);
		Page<ApiKey> result = StringUtils.hasText(routeName)
				? apiKeyRepository.findByRouteName(routeName.trim(), pageable)
				: apiKeyRepository.findAll(pageable);
		return PageUtils.toDto(result, this::toDto);
	}

	/**
	 * Finds an API key.
	 *
	 * @param id the id
	 * @return the API key
	 */
	@Override
	@Transactional(readOnly = true)
	public ApiKeyDto findById(Long id) {
		return toDto(find(id));
	}

	/**
	 * Generates a new API key for a route.
	 *
	 * @param request the data of the key
	 * @return the created key including its value
	 */
	@Override
	@Transactional
	public ApiKeyCreatedDto create(ApiKeyRequestDto request) {
		String routeName = request.routeName().trim();
		routeReferenceService.requireExistingRoute(routeName);

		String rawKey = ApiKeyGenerator.generate();
		ApiKey apiKey = new ApiKey();
		apiKey.setRouteName(routeName);
		apiKey.setKeyHash(HashUtils.sha256Hex(rawKey));
		apiKey.setExpirationDatetime(TimeUtils.toLocalDateTime(request.expirationDatetime()));
		if (request.active() != null) {
			apiKey.setActive(request.active());
		}
		ApiKey saved = apiKeyRepository.save(apiKey);
		return new ApiKeyCreatedDto(saved.getId(), saved.getRouteName(), rawKey,
				TimeUtils.toInstant(saved.getExpirationDatetime()), saved.isActive(),
				TimeUtils.toInstant(saved.getCreationDatetime()));
	}

	/**
	 * Updates the expiration or the active flag of an API key.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated key
	 */
	@Override
	@Transactional
	public ApiKeyDto update(Long id, ApiKeyUpdateDto request) {
		ApiKey apiKey = find(id);
		apiKey.setExpirationDatetime(TimeUtils.toLocalDateTime(request.expirationDatetime()));
		if (request.active() != null) {
			apiKey.setActive(request.active());
		}
		return toDto(apiKeyRepository.save(apiKey));
	}

	/**
	 * Deletes an API key.
	 *
	 * @param id the id
	 */
	@Override
	@Transactional
	public void delete(Long id) {
		apiKeyRepository.delete(find(id));
	}

	/**
	 * Finds an API key or fails with a 404.
	 *
	 * @param id the id
	 * @return the API key
	 */
	private ApiKey find(Long id) {
		return apiKeyRepository.findById(id)
				.orElseThrow(() -> ServicioException.notFound(Constants.API_KEY_LABEL, id));
	}

	/**
	 * Converts the entity into a DTO. Neither the key nor its hash is included.
	 *
	 * @param apiKey the entity
	 * @return the DTO
	 */
	private ApiKeyDto toDto(ApiKey apiKey) {
		return new ApiKeyDto(apiKey.getId(), apiKey.getRouteName(),
				TimeUtils.toInstant(apiKey.getExpirationDatetime()), apiKey.isActive(),
				TimeUtils.toInstant(apiKey.getCreationDatetime()),
				TimeUtils.toInstant(apiKey.getModificationDatetime()));
	}

}
