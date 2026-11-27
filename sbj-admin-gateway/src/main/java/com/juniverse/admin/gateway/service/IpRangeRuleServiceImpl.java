package com.juniverse.admin.gateway.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.juniverse.admin.gateway.dto.IpRangeRuleDto;
import com.juniverse.admin.gateway.dto.IpRangeRuleRequestDto;
import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.model.IpRangeRule;
import com.juniverse.admin.gateway.repository.IpRangeRuleRepository;
import com.juniverse.admin.gateway.util.Constants;
import com.juniverse.admin.gateway.util.PageUtils;
import com.juniverse.admin.gateway.util.TextUtils;
import com.juniverse.admin.gateway.util.TimeUtils;

import lombok.RequiredArgsConstructor;

/**
 * Default {@link IpRangeRuleService}. The gateway applies the changes when its
 * IP rules cache expires.
 *
 * @author Java Universe
 */
@Service
@RequiredArgsConstructor
public class IpRangeRuleServiceImpl implements IpRangeRuleService {

	/** The IP range rule repository. */
	private final IpRangeRuleRepository ipRangeRuleRepository;

	/** The route reference service. */
	private final RouteReferenceService routeReferenceService;

	/**
	 * Finds a page of rules.
	 *
	 * @param routeName the route to filter by
	 * @param page      the zero based page number
	 * @param size      the page size
	 * @return the page
	 */
	@Override
	@Transactional(readOnly = true)
	public PageDto<IpRangeRuleDto> findAll(String routeName, int page, int size) {
		Pageable pageable = PageUtils.pageable(page, size);
		Page<IpRangeRule> result = StringUtils.hasText(routeName)
				? ipRangeRuleRepository.findByRouteName(routeName.trim(), pageable)
				: ipRangeRuleRepository.findAll(pageable);
		return PageUtils.toDto(result, this::toDto);
	}

	/**
	 * Finds a rule.
	 *
	 * @param id the id
	 * @return the rule
	 */
	@Override
	@Transactional(readOnly = true)
	public IpRangeRuleDto findById(Long id) {
		return toDto(find(id));
	}

	/**
	 * Creates a rule.
	 *
	 * @param request the data of the rule
	 * @return the created rule
	 */
	@Override
	@Transactional
	public IpRangeRuleDto create(IpRangeRuleRequestDto request) {
		IpRangeRule rule = new IpRangeRule();
		apply(rule, request);
		return toDto(ipRangeRuleRepository.save(rule));
	}

	/**
	 * Updates a rule.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated rule
	 */
	@Override
	@Transactional
	public IpRangeRuleDto update(Long id, IpRangeRuleRequestDto request) {
		IpRangeRule rule = find(id);
		apply(rule, request);
		return toDto(ipRangeRuleRepository.save(rule));
	}

	/**
	 * Deletes a rule.
	 *
	 * @param id the id
	 */
	@Override
	@Transactional
	public void delete(Long id) {
		ipRangeRuleRepository.delete(find(id));
	}

	/**
	 * Finds a rule or fails with a 404.
	 *
	 * @param id the id
	 * @return the rule
	 */
	private IpRangeRule find(Long id) {
		return ipRangeRuleRepository.findById(id)
				.orElseThrow(() -> ServicioException.notFound(Constants.IP_RANGE_RULE_LABEL, id));
	}

	/**
	 * Copies the request into the entity. A blank route name means every route.
	 *
	 * @param rule    the entity
	 * @param request the request
	 */
	private void apply(IpRangeRule rule, IpRangeRuleRequestDto request) {
		String routeName = TextUtils.blankToNull(request.routeName());
		if (routeName != null) {
			routeReferenceService.requireExistingRoute(routeName);
		}
		rule.setRouteName(routeName);
		rule.setCidr(request.cidr().trim());
		rule.setRuleType(request.ruleType());
		if (request.active() != null) {
			rule.setActive(request.active());
		}
	}

	/**
	 * Converts the entity into a DTO.
	 *
	 * @param rule the entity
	 * @return the DTO
	 */
	private IpRangeRuleDto toDto(IpRangeRule rule) {
		return new IpRangeRuleDto(rule.getId(), rule.getRouteName(), rule.getCidr(), rule.getRuleType(),
				rule.isActive(), TimeUtils.toInstant(rule.getCreationDatetime()),
				TimeUtils.toInstant(rule.getModificationDatetime()));
	}

}
