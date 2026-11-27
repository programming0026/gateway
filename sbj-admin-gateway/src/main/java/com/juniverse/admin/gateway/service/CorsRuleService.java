package com.juniverse.admin.gateway.service;

import com.juniverse.admin.gateway.dto.CorsRuleDto;
import com.juniverse.admin.gateway.dto.CorsRuleRequestDto;
import com.juniverse.admin.gateway.dto.PageDto;

/**
 * Administers the CORS rules.
 *
 * @author Java Universe
 */
public interface CorsRuleService {

	/**
	 * Finds a page of rules.
	 *
	 * @param routeName the route to filter by, may be blank
	 * @param page      the zero based page number
	 * @param size      the page size
	 * @return the page
	 */
	PageDto<CorsRuleDto> findAll(String routeName, int page, int size);

	/**
	 * Finds a rule.
	 *
	 * @param id the id
	 * @return the rule
	 */
	CorsRuleDto findById(Long id);

	/**
	 * Creates a rule.
	 *
	 * @param request the data
	 * @return the created rule
	 */
	CorsRuleDto create(CorsRuleRequestDto request);

	/**
	 * Updates a rule.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated rule
	 */
	CorsRuleDto update(Long id, CorsRuleRequestDto request);

	/**
	 * Deletes a rule.
	 *
	 * @param id the id
	 */
	void delete(Long id);
}
