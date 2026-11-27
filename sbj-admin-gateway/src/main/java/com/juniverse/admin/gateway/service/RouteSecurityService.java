package com.juniverse.admin.gateway.service;

import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.dto.RouteSecurityDto;
import com.juniverse.admin.gateway.dto.RouteSecurityRequestDto;

/**
 * Administration of the authentication required by each route.
 *
 * @author Java Universe
 */
public interface RouteSecurityService {

	/**
	 * Finds a page of route security configurations.
	 *
	 * @param routeName the route to filter by (null or blank: all)
	 * @param page      the zero based page number
	 * @param size      the page size
	 * @return the page
	 */
	PageDto<RouteSecurityDto> findAll(String routeName, int page, int size);

	/**
	 * Finds a route security configuration.
	 *
	 * @param id the id
	 * @return the configuration
	 */
	RouteSecurityDto findById(Long id);

	/**
	 * Creates the security configuration of a route. A route can only have one.
	 *
	 * @param request the data of the configuration
	 * @return the created configuration
	 */
	RouteSecurityDto create(RouteSecurityRequestDto request);

	/**
	 * Updates a security configuration. The stored JWT key is kept when the
	 * request has none and the algorithm does not change.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated configuration
	 */
	RouteSecurityDto update(Long id, RouteSecurityRequestDto request);

	/**
	 * Deletes a security configuration; the route falls back to the default mode.
	 *
	 * @param id the id
	 */
	void delete(Long id);

}
