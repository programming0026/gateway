package com.juniverse.admin.gateway.service;

import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.dto.RequiredHeaderDto;
import com.juniverse.admin.gateway.dto.RequiredHeaderRequestDto;

/**
 * Administration of the required headers.
 *
 * @author Java Universe
 */
public interface RequiredHeaderService {

	/**
	 * Finds a page of required headers.
	 *
	 * @param routeName the route to filter by (null or blank: all)
	 * @param page      the zero based page number
	 * @param size      the page size
	 * @return the page
	 */
	PageDto<RequiredHeaderDto> findAll(String routeName, int page, int size);

	/**
	 * Finds a required header.
	 *
	 * @param id the id
	 * @return the required header
	 */
	RequiredHeaderDto findById(Long id);

	/**
	 * Creates a required header.
	 *
	 * @param request the data of the required header
	 * @return the created required header
	 */
	RequiredHeaderDto create(RequiredHeaderRequestDto request);

	/**
	 * Updates a required header.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated required header
	 */
	RequiredHeaderDto update(Long id, RequiredHeaderRequestDto request);

	/**
	 * Deletes a required header.
	 *
	 * @param id the id
	 */
	void delete(Long id);

}
