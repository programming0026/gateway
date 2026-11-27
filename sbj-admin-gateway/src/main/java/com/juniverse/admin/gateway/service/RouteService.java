package com.juniverse.admin.gateway.service;

import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.dto.RouteDto;
import com.juniverse.admin.gateway.dto.RouteRequestDto;

/**
 * Administration of the routes.
 *
 * @author Java Universe
 */
public interface RouteService {

	/**
	 * Finds a page of routes.
	 *
	 * @param page the zero based page number
	 * @param size the page size
	 * @return the page
	 */
	PageDto<RouteDto> findAll(int page, int size);

	/**
	 * Finds a route.
	 *
	 * @param id the id
	 * @return the route
	 */
	RouteDto findById(Long id);

	/**
	 * Creates a route and asks the gateway to reload its routes.
	 *
	 * @param request the data of the route
	 * @return the created route
	 */
	RouteDto create(RouteRequestDto request);

	/**
	 * Updates a route and asks the gateway to reload its routes. A route that
	 * other rules refer to cannot be renamed.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated route
	 */
	RouteDto update(Long id, RouteRequestDto request);

	/**
	 * Deletes a route and asks the gateway to reload its routes. A route that
	 * other rules refer to cannot be deleted.
	 *
	 * @param id the id
	 */
	void delete(Long id);

}
