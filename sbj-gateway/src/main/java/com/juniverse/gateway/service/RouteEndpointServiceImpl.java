package com.juniverse.gateway.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.juniverse.gateway.model.RouteEndpoint;
import com.juniverse.gateway.repository.RouteEndpointRepository;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;

/**
 * Default {@link RouteEndpointService}. A failure is not hidden: building the routes without their
 * endpoints would expose the whole legacy path of a route, so the build fails and the gateway keeps the
 * routes it already has.
 *
 * @author Java Universe
 */
@Service
@RequiredArgsConstructor
public class RouteEndpointServiceImpl implements RouteEndpointService {

	/** The route endpoint repository. */
	private final RouteEndpointRepository routeEndpointRepository;

	/**
	 * Loads the endpoints of every route.
	 *
	 * @return the endpoints by route name
	 */
	@Override
	public Mono<Map<String, List<RouteEndpoint>>> findAll() {
		return routeEndpointRepository.findAllByOrderByPositionAscIdAsc().collectList().map(endpoints -> {
			Map<String, List<RouteEndpoint>> byRoute = new LinkedHashMap<>();
			for (RouteEndpoint endpoint : endpoints) {
				byRoute.computeIfAbsent(endpoint.getRouteName(), name -> new java.util.ArrayList<>()).add(endpoint);
			}
			return byRoute;
		});
	}
}
