package com.juniverse.admin.gateway.service;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.juniverse.admin.gateway.dto.CorsRuleDto;
import com.juniverse.admin.gateway.dto.CorsRuleRequestDto;
import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.enums.RouteChangeType;
import com.juniverse.admin.gateway.enums.RouteMethod;
import com.juniverse.admin.gateway.event.RouteChangedEvent;
import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.model.CorsRule;
import com.juniverse.admin.gateway.repository.CorsRuleRepository;
import com.juniverse.admin.gateway.util.Constants;
import com.juniverse.admin.gateway.util.PageUtils;
import com.juniverse.admin.gateway.util.TextUtils;
import com.juniverse.admin.gateway.util.TimeUtils;

import lombok.RequiredArgsConstructor;

/**
 * Default {@link CorsRuleService}. A route has at most one rule and there is at most one rule for
 * every route. The gateway builds the CORS policy into its routes, so every change asks it to reload
 * them (after the commit).
 *
 * @author Java Universe
 */
@Service
@RequiredArgsConstructor
public class CorsRuleServiceImpl implements CorsRuleService {

	/** Methods allowed when the request does not list any (the "simple" ones). */
	private static final List<RouteMethod> DEFAULT_METHODS = List.of(RouteMethod.GET, RouteMethod.HEAD,
			RouteMethod.POST);

	/** Separator of the stored lists. */
	private static final String SEPARATOR = ",";

	/** The CORS rule repository. */
	private final CorsRuleRepository corsRuleRepository;

	/** The route reference service. */
	private final RouteReferenceService routeReferenceService;

	/** The event publisher: a change refreshes the routes of the gateway, which carry the CORS policy. */
	private final ApplicationEventPublisher eventPublisher;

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
	public PageDto<CorsRuleDto> findAll(String routeName, int page, int size) {
		Pageable pageable = PageUtils.pageable(page, size);
		Page<CorsRule> result = StringUtils.hasText(routeName)
				? corsRuleRepository.findByRouteName(routeName.trim(), pageable)
				: corsRuleRepository.findAll(pageable);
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
	public CorsRuleDto findById(Long id) {
		return toDto(find(id));
	}

	/**
	 * Creates a rule.
	 *
	 * @param request the data
	 * @return the created rule
	 */
	@Override
	@Transactional
	public CorsRuleDto create(CorsRuleRequestDto request) {
		String routeName = TextUtils.blankToNull(request.routeName());
		requireFreeScope(routeName, null);
		CorsRule rule = new CorsRule();
		apply(rule, routeName, request);
		CorsRule saved = corsRuleRepository.save(rule);
		publishChange(RouteChangeType.CREATED);
		return toDto(saved);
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
	public CorsRuleDto update(Long id, CorsRuleRequestDto request) {
		CorsRule rule = find(id);
		String routeName = TextUtils.blankToNull(request.routeName());
		requireFreeScope(routeName, id);
		apply(rule, routeName, request);
		CorsRule saved = corsRuleRepository.save(rule);
		publishChange(RouteChangeType.UPDATED);
		return toDto(saved);
	}

	/**
	 * Deletes a rule.
	 *
	 * @param id the id
	 */
	@Override
	@Transactional
	public void delete(Long id) {
		corsRuleRepository.delete(find(id));
		publishChange(RouteChangeType.DELETED);
	}

	private void publishChange(RouteChangeType type) {
		eventPublisher.publishEvent(new RouteChangedEvent(null, type));
	}

	private CorsRule find(Long id) {
		return corsRuleRepository.findById(id)
				.orElseThrow(() -> ServicioException.notFound(Constants.CORS_RULE_LABEL, id));
	}

	/**
	 * Checks that the route (or every route) has no other rule, and that the route exists.
	 *
	 * @param routeName the route, or null for every route
	 * @param id        the id of the rule being updated, or null when creating
	 */
	private void requireFreeScope(String routeName, Long id) {
		if (routeName == null) {
			boolean taken = id == null ? corsRuleRepository.existsByRouteNameIsNull()
					: corsRuleRepository.existsByRouteNameIsNullAndIdNot(id);
			if (taken) {
				throw ServicioException.conflict(Constants.CORS_GLOBAL_RULE_EXISTS_MESSAGE);
			}
			return;
		}
		routeReferenceService.requireExistingRoute(routeName);
		boolean taken = id == null ? corsRuleRepository.existsByRouteName(routeName)
				: corsRuleRepository.existsByRouteNameAndIdNot(routeName, id);
		if (taken) {
			throw ServicioException.conflict(String.format(Constants.CORS_RULE_EXISTS_FORMAT, routeName));
		}
	}

	private void apply(CorsRule rule, String routeName, CorsRuleRequestDto request) {
		rule.setRouteName(routeName);
		rule.setAllowedOrigins(join(request.allowedOrigins().stream().map(String::trim).toList()));
		List<RouteMethod> methods = request.allowedMethods() == null || request.allowedMethods().isEmpty()
				? DEFAULT_METHODS
				: request.allowedMethods();
		rule.setAllowedMethods(join(methods.stream().map(RouteMethod::name).toList()));
		List<String> headers = request.allowedHeaders() == null || request.allowedHeaders().isEmpty() ? List.of("*")
				: request.allowedHeaders();
		rule.setAllowedHeaders(join(headers));
		rule.setExposedHeaders(request.exposedHeaders() == null || request.exposedHeaders().isEmpty() ? null
				: join(request.exposedHeaders()));
		rule.setAllowCredentials(Boolean.TRUE.equals(request.allowCredentials()));
		rule.setMaxAgeSeconds(request.maxAgeSeconds() == null ? 3600 : request.maxAgeSeconds());
		if (request.active() != null) {
			rule.setActive(request.active());
		}
	}

	private static String join(List<String> values) {
		return values.stream().map(String::trim).filter(value -> !value.isEmpty()).distinct()
				.collect(Collectors.joining(SEPARATOR));
	}

	private static List<String> split(String value) {
		if (value == null || value.isBlank()) {
			return List.of();
		}
		return Arrays.stream(value.split(SEPARATOR)).map(String::trim).filter(item -> !item.isEmpty()).toList();
	}

	private CorsRuleDto toDto(CorsRule rule) {
		List<RouteMethod> methods = split(rule.getAllowedMethods()).stream()
				.filter(name -> Arrays.stream(RouteMethod.values()).anyMatch(method -> method.name().equals(name)))
				.map(RouteMethod::valueOf).toList();
		return new CorsRuleDto(rule.getId(), rule.getRouteName(), split(rule.getAllowedOrigins()), methods,
				split(rule.getAllowedHeaders()), split(rule.getExposedHeaders()), rule.isAllowCredentials(),
				rule.getMaxAgeSeconds(), rule.isActive(), TimeUtils.toInstant(rule.getCreationDatetime()),
				TimeUtils.toInstant(rule.getModificationDatetime()));
	}
}
