package com.juniverse.gateway.service;

import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import com.juniverse.gateway.model.Route;
import com.juniverse.gateway.repository.RouteRepository;

import reactor.core.publisher.Flux;

/**
 * The Class ApiRouteServiceImpl.
 */
@Service
@AllArgsConstructor
public class RouteServiceImpl implements RouteService {

	/** The api route repository. */
	private final RouteRepository apiRouteRepository;

	/**
	 * Find api routes.
	 *
	 * @return the flux
	 */
	@Override
	public Flux<Route> findApiRoutes() {
		return apiRouteRepository.findAll();
	}

}
