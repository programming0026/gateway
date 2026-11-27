package com.juniverse.admin.gateway.service;

import com.juniverse.admin.gateway.dto.IpRangeRuleDto;
import com.juniverse.admin.gateway.dto.IpRangeRuleRequestDto;
import com.juniverse.admin.gateway.dto.PageDto;

/**
 * Administration of the IP range rules.
 *
 * @author Java Universe
 */
public interface IpRangeRuleService {

	/**
	 * Finds a page of rules.
	 *
	 * @param routeName the route to filter by (null or blank: all)
	 * @param page      the zero based page number
	 * @param size      the page size
	 * @return the page
	 */
	PageDto<IpRangeRuleDto> findAll(String routeName, int page, int size);

	/**
	 * Finds a rule.
	 *
	 * @param id the id
	 * @return the rule
	 */
	IpRangeRuleDto findById(Long id);

	/**
	 * Creates a rule.
	 *
	 * @param request the data of the rule
	 * @return the created rule
	 */
	IpRangeRuleDto create(IpRangeRuleRequestDto request);

	/**
	 * Updates a rule.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated rule
	 */
	IpRangeRuleDto update(Long id, IpRangeRuleRequestDto request);

	/**
	 * Deletes a rule.
	 *
	 * @param id the id
	 */
	void delete(Long id);

}
