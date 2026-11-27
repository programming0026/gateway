package com.juniverse.gateway.service;

import com.juniverse.gateway.model.Route;

import reactor.core.publisher.Flux;

/**
 * The Interface ApiRouteService.
 */
public interface RouteService {

	  /**
  	 * Find api routes.
  	 *
  	 * @return the flux
  	 */
  	Flux<Route> findApiRoutes();
}