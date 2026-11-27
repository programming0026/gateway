package com.juniverse.admin.gateway.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.dto.RateLimitDto;
import com.juniverse.admin.gateway.dto.RateLimitRequestDto;
import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.model.RateLimit;
import com.juniverse.admin.gateway.repository.RateLimitRepository;
import com.juniverse.admin.gateway.util.Constants;
import com.juniverse.admin.gateway.util.PageUtils;
import com.juniverse.admin.gateway.util.TimeUtils;

import lombok.RequiredArgsConstructor;

/**
 * Default {@link RateLimitService}. The gateway applies the changes when its
 * rate limit cache expires.
 *
 * @author Java Universe
 */
@Service
@RequiredArgsConstructor
public class RateLimitServiceImpl implements RateLimitService {

	/** Description of the resource used in the messages. */
	private static final String RESOURCE = "rate limit";

	/** The rate limit repository. */
	private final RateLimitRepository rateLimitRepository;

	/** The route reference service. */
	private final RouteReferenceService routeReferenceService;

	/**
	 * Finds a page of rate limits.
	 *
	 * @param routeName the route to filter by
	 * @param page      the zero based page number
	 * @param size      the page size
	 * @return the page
	 */
	@Override
	@Transactional(readOnly = true)
	public PageDto<RateLimitDto> findAll(String routeName, int page, int size) {
		Pageable pageable = PageUtils.pageable(page, size);
		Page<RateLimit> result = StringUtils.hasText(routeName)
				? rateLimitRepository.findByRouteName(routeName.trim(), pageable)
				: rateLimitRepository.findAll(pageable);
		return PageUtils.toDto(result, this::toDto);
	}

	/**
	 * Finds a rate limit.
	 *
	 * @param id the id
	 * @return the rate limit
	 */
	@Override
	@Transactional(readOnly = true)
	public RateLimitDto findById(Long id) {
		return toDto(find(id));
	}

	/**
	 * Creates the rate limit of a route.
	 *
	 * @param request the data of the rate limit
	 * @return the created rate limit
	 */
	@Override
	@Transactional
	public RateLimitDto create(RateLimitRequestDto request) {
		String routeName = request.routeName().trim();
		routeReferenceService.requireExistingRoute(routeName);
		if (rateLimitRepository.existsByRouteName(routeName)) {
			throw ServicioException.conflict(String.format(Constants.ROUTE_SETTING_EXISTS_FORMAT, routeName, RESOURCE));
		}
		RateLimit rateLimit = new RateLimit();
		apply(rateLimit, request);
		return toDto(rateLimitRepository.save(rateLimit));
	}

	/**
	 * Updates a rate limit.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated rate limit
	 */
	@Override
	@Transactional
	public RateLimitDto update(Long id, RateLimitRequestDto request) {
		RateLimit rateLimit = find(id);
		String routeName = request.routeName().trim();
		if (!rateLimit.getRouteName().equals(routeName)) {
			routeReferenceService.requireExistingRoute(routeName);
			if (rateLimitRepository.existsByRouteNameAndIdNot(routeName, id)) {
				throw ServicioException
						.conflict(String.format(Constants.ROUTE_SETTING_EXISTS_FORMAT, routeName, RESOURCE));
			}
		}
		apply(rateLimit, request);
		return toDto(rateLimitRepository.save(rateLimit));
	}

	/**
	 * Deletes a rate limit.
	 *
	 * @param id the id
	 */
	@Override
	@Transactional
	public void delete(Long id) {
		rateLimitRepository.delete(find(id));
	}

	/**
	 * Finds a rate limit or fails with a 404.
	 *
	 * @param id the id
	 * @return the rate limit
	 */
	private RateLimit find(Long id) {
		return rateLimitRepository.findById(id)
				.orElseThrow(() -> ServicioException.notFound(Constants.RATE_LIMIT_LABEL, id));
	}

	/**
	 * Copies the request into the entity.
	 *
	 * @param rateLimit the entity
	 * @param request   the request
	 */
	private void apply(RateLimit rateLimit, RateLimitRequestDto request) {
		rateLimit.setRouteName(request.routeName().trim());
		rateLimit.setReplenishRate(request.replenishRate());
		rateLimit.setBurstCapacity(request.burstCapacity());
		rateLimit.setIdentityReplenishRate(request.identityReplenishRate());
		rateLimit.setIdentityBurstCapacity(request.identityBurstCapacity());
		rateLimit.setDailyQuota(request.dailyQuota());
		rateLimit.setMonthlyQuota(request.monthlyQuota());
		if (request.active() != null) {
			rateLimit.setActive(request.active());
		}
	}

	/**
	 * Converts the entity into a DTO.
	 *
	 * @param rateLimit the entity
	 * @return the DTO
	 */
	private RateLimitDto toDto(RateLimit rateLimit) {
		return new RateLimitDto(rateLimit.getId(), rateLimit.getRouteName(), rateLimit.getReplenishRate(),
				rateLimit.getBurstCapacity(), rateLimit.getIdentityReplenishRate(),
				rateLimit.getIdentityBurstCapacity(), rateLimit.getDailyQuota(), rateLimit.getMonthlyQuota(),
				rateLimit.isActive(),
				TimeUtils.toInstant(rateLimit.getCreationDatetime()),
				TimeUtils.toInstant(rateLimit.getModificationDatetime()));
	}

}
