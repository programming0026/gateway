package com.juniverse.security.gateway.service;

import com.juniverse.security.gateway.dto.ApiKeyCreatedDto;
import com.juniverse.security.gateway.dto.ApiKeyDto;
import com.juniverse.security.gateway.dto.ApiKeyRequestDto;
import com.juniverse.security.gateway.dto.PageDto;

/**
 * API keys that an OAuth2 client generates for its own routes. Only the hash of a key is stored
 * (in the table that the gateway reads), so the key value can only be seen when it is generated.
 *
 * @author Java Universe
 */
public interface ClientApiKeyService {

	/**
	 * Generates an API key for a route of the client.
	 *
	 * @param clientId the client id (subject of its access token)
	 * @param request  the data of the key
	 * @return the key, including its value (the only time it is returned)
	 */
	ApiKeyCreatedDto create(String clientId, ApiKeyRequestDto request);

	/**
	 * Finds a page of the API keys of the client.
	 *
	 * @param clientId the client id
	 * @param page     the zero based page number
	 * @param size     the page size
	 * @return the page
	 */
	PageDto<ApiKeyDto> findAll(String clientId, int page, int size);

	/**
	 * Revokes (deletes) an API key of the client.
	 *
	 * @param clientId the client id
	 * @param id       the id of the key
	 */
	void delete(String clientId, Long id);

}
