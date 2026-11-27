package com.juniverse.admin.gateway.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.repository.ApiKeyRepository;
import com.juniverse.admin.gateway.repository.CorsRuleRepository;
import com.juniverse.admin.gateway.repository.IpRangeRuleRepository;
import com.juniverse.admin.gateway.repository.RateLimitRepository;
import com.juniverse.admin.gateway.repository.RequiredHeaderRepository;
import com.juniverse.admin.gateway.repository.RouteRepository;
import com.juniverse.admin.gateway.repository.RouteSecurityRepository;
import com.juniverse.admin.gateway.util.Constants;

import lombok.RequiredArgsConstructor;

/**
 * Default {@link RouteReferenceService}.
 *
 * @author Java Universe
 */
@Service
@RequiredArgsConstructor
public class RouteReferenceServiceImpl implements RouteReferenceService {

	/** The route repository. */
	private final RouteRepository routeRepository;

	/** The IP range rule repository. */
	private final IpRangeRuleRepository ipRangeRuleRepository;

	/** The rate limit repository. */
	private final RateLimitRepository rateLimitRepository;

	/** The route security repository. */
	private final RouteSecurityRepository routeSecurityRepository;

	/** The API key repository. */
	private final ApiKeyRepository apiKeyRepository;

	/** The required header repository. */
	private final RequiredHeaderRepository requiredHeaderRepository;

	/** The CORS rule repository. */
	private final CorsRuleRepository corsRuleRepository;

	/**
	 * Checks that a route with the name exists.
	 *
	 * @param routeName the route name
	 */
	@Override
	@Transactional(readOnly = true)
	public void requireExistingRoute(String routeName) {
		if (!routeRepository.existsByName(routeName)) {
			throw ServicioException.badRequest(String.format(Constants.ROUTE_DOES_NOT_EXIST_FORMAT, routeName));
		}
	}

	/**
	 * Checks whether any rule refers to the route.
	 *
	 * @param routeName the route name
	 * @return {@code true} if at least one rule refers to it
	 */
	@Override
	@Transactional(readOnly = true)
	public boolean isReferenced(String routeName) {
		return ipRangeRuleRepository.existsByRouteName(routeName) || rateLimitRepository.existsByRouteName(routeName)
				|| routeSecurityRepository.existsByRouteName(routeName)
				|| apiKeyRepository.existsByRouteName(routeName)
				|| requiredHeaderRepository.existsByRouteName(routeName)
				|| corsRuleRepository.existsByRouteName(routeName);
	}

}
