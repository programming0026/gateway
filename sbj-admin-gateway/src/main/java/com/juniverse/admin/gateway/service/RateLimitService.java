package com.juniverse.admin.gateway.service;

import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.dto.RateLimitDto;
import com.juniverse.admin.gateway.dto.RateLimitRequestDto;

/**
 * Administration of the rate limits.
 *
 * @author Java Universe
 */
public interface RateLimitService {

	/**
	 * Finds a page of rate limits.
	 *
	 * @param routeName the route to filter by (null or blank: all)
	 * @param page      the zero based page number
	 * @param size      the page size
	 * @return the page
	 */
	PageDto<RateLimitDto> findAll(String routeName, int page, int size);

	/**
	 * Finds a rate limit.
	 *
	 * @param id the id
	 * @return the rate limit
	 */
	RateLimitDto findById(Long id);

	/**
	 * Creates the rate limit of a route. A route can only have one.
	 *
	 * @param request the data of the rate limit
	 * @return the created rate limit
	 */
	RateLimitDto create(RateLimitRequestDto request);

	/**
	 * Updates a rate limit.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated rate limit
	 */
	RateLimitDto update(Long id, RateLimitRequestDto request);

	/**
	 * Deletes a rate limit; the route falls back to the default limit.
	 *
	 * @param id the id
	 */
	void delete(Long id);

}
