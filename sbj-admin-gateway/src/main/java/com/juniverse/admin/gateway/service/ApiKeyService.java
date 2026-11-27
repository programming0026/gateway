package com.juniverse.admin.gateway.service;

import com.juniverse.admin.gateway.dto.ApiKeyCreatedDto;
import com.juniverse.admin.gateway.dto.ApiKeyDto;
import com.juniverse.admin.gateway.dto.ApiKeyRequestDto;
import com.juniverse.admin.gateway.dto.ApiKeyUpdateDto;
import com.juniverse.admin.gateway.dto.PageDto;

/**
 * Administration of the API keys. Only the hash of a key is stored, so the key
 * value can only be seen when it is created.
 *
 * @author Java Universe
 */
public interface ApiKeyService {

	/**
	 * Finds a page of API keys.
	 *
	 * @param routeName the route to filter by (null or blank: all)
	 * @param page      the zero based page number
	 * @param size      the page size
	 * @return the page
	 */
	PageDto<ApiKeyDto> findAll(String routeName, int page, int size);

	/**
	 * Finds an API key.
	 *
	 * @param id the id
	 * @return the API key
	 */
	ApiKeyDto findById(Long id);

	/**
	 * Generates a new API key for a route.
	 *
	 * @param request the data of the key
	 * @return the created key, including its value (the only time it is returned)
	 */
	ApiKeyCreatedDto create(ApiKeyRequestDto request);

	/**
	 * Updates the expiration or the active flag of an API key.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated key
	 */
	ApiKeyDto update(Long id, ApiKeyUpdateDto request);

	/**
	 * Deletes (revokes) an API key.
	 *
	 * @param id the id
	 */
	void delete(Long id);

}
