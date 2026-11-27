package com.juniverse.admin.gateway.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.juniverse.admin.gateway.dto.EndpointLimitsDto;
import com.juniverse.admin.gateway.dto.RouteEndpointDto;
import com.juniverse.admin.gateway.dto.RouteEndpointRequestDto;
import com.juniverse.admin.gateway.enums.RouteMethod;
import com.juniverse.admin.gateway.model.RouteEndpoint;
import com.juniverse.admin.gateway.repository.RouteEndpointRepository;

import lombok.RequiredArgsConstructor;

/**
 * Default {@link RouteEndpointService}.
 *
 * @author Java Universe
 */
@Service
@RequiredArgsConstructor
public class RouteEndpointServiceImpl implements RouteEndpointService {

	/** The route endpoint repository. */
	private final RouteEndpointRepository routeEndpointRepository;

	/**
	 * Finds the endpoints of some routes.
	 *
	 * @param routeNames the route names
	 * @return the endpoints by route name
	 */
	@Override
	@Transactional(readOnly = true)
	public Map<String, List<RouteEndpointDto>> findByRoutes(Collection<String> routeNames) {
		Map<String, List<RouteEndpointDto>> byRoute = new LinkedHashMap<>();
		if (routeNames.isEmpty()) {
			return byRoute;
		}
		for (RouteEndpoint endpoint : routeEndpointRepository.findByRouteNameInOrderByPositionAscIdAsc(routeNames)) {
			byRoute.computeIfAbsent(endpoint.getRouteName(), name -> new ArrayList<>()).add(toDto(endpoint));
		}
		return byRoute;
	}

	/**
	 * Replaces the endpoints of a route.
	 *
	 * @param previousName the name the route had, or null
	 * @param routeName    the name of the route
	 * @param endpoints    the new endpoints
	 * @return the saved endpoints
	 */
	@Override
	@Transactional
	public List<RouteEndpointDto> replace(String previousName, String routeName, List<RouteEndpointRequestDto> endpoints) {
		if (previousName != null && !previousName.equals(routeName)) {
			routeEndpointRepository.deleteByRouteName(previousName);
		}
		routeEndpointRepository.deleteByRouteName(routeName);
		List<RouteEndpointDto> saved = new ArrayList<>();
		for (int position = 0; position < endpoints.size(); position++) {
			RouteEndpointRequestDto request = endpoints.get(position);
			RouteEndpoint endpoint = new RouteEndpoint();
			endpoint.setRouteName(routeName);
			endpoint.setPath(request.path().trim());
			endpoint.setMethods(joinMethods(request.methods()));
			endpoint.setEnabled(request.enabled() == null || request.enabled());
			endpoint.setAuthMode(request.authMode());
			EndpointLimitsDto limits = request.limits();
			if (limits != null) {
				endpoint.setReplenishRate(limits.replenishRate());
				endpoint.setBurstCapacity(limits.burstCapacity());
				endpoint.setIdentityReplenishRate(limits.identityReplenishRate());
				endpoint.setIdentityBurstCapacity(limits.identityBurstCapacity());
				endpoint.setDailyQuota(limits.dailyQuota());
				endpoint.setMonthlyQuota(limits.monthlyQuota());
			}
			endpoint.setPosition(position);
			saved.add(toDto(routeEndpointRepository.save(endpoint)));
		}
		return saved;
	}

	/**
	 * Deletes the endpoints of a route.
	 *
	 * @param routeName the name of the route
	 */
	@Override
	@Transactional
	public void deleteByRoute(String routeName) {
		routeEndpointRepository.deleteByRouteName(routeName);
	}

	private static String joinMethods(List<RouteMethod> methods) {
		if (methods == null || methods.isEmpty()) {
			return null;
		}
		return methods.stream().distinct().map(RouteMethod::name).collect(Collectors.joining(","));
	}

	private static RouteEndpointDto toDto(RouteEndpoint endpoint) {
		List<RouteMethod> methods = endpoint.getMethods() == null || endpoint.getMethods().isBlank() ? List.of()
				: Arrays.stream(endpoint.getMethods().split(",")).map(String::trim)
						.filter(name -> Arrays.stream(RouteMethod.values()).anyMatch(method -> method.name().equals(name)))
						.map(RouteMethod::valueOf).toList();
		EndpointLimitsDto limits = new EndpointLimitsDto(endpoint.getReplenishRate(), endpoint.getBurstCapacity(),
				endpoint.getIdentityReplenishRate(), endpoint.getIdentityBurstCapacity(), endpoint.getDailyQuota(),
				endpoint.getMonthlyQuota());
		return new RouteEndpointDto(endpoint.getId(), endpoint.getPath(), methods, endpoint.isEnabled(),
				endpoint.getAuthMode(), limits.isEmpty() ? null : limits);
	}
}
