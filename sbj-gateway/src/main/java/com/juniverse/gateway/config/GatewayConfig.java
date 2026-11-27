package com.juniverse.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.cloud.gateway.config.GlobalCorsProperties;

import com.juniverse.gateway.service.CorsPolicyService;
import com.juniverse.gateway.service.RouteEndpointService;
import com.juniverse.gateway.service.PathRouteLocatorImpl;
import com.juniverse.gateway.service.RouteService;

/**
 * The Class GatewayConfig.
 *
 * @author Java Universe
 */
@Configuration
public class GatewayConfig {


	/**
	 * Route locator.
	 *
	 * @param apiRouteService the api route service
	 * @param routeLocatorBuilder the route locator builder
	 * @return the route locator
	 */
	@Bean
	public RouteLocator routeLocator(RouteService apiRouteService, RouteLocatorBuilder routeLocatorBuilder,
			CorsPolicyService corsPolicyService, RouteEndpointService routeEndpointService,
			GlobalCorsProperties globalCorsProperties) {
		return new PathRouteLocatorImpl(apiRouteService, routeLocatorBuilder, corsPolicyService, routeEndpointService,
				globalCorsProperties);
	}

}
