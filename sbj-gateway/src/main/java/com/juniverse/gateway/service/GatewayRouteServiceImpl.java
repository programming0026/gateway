package com.juniverse.gateway.service;

import lombok.AllArgsConstructor;
import org.springframework.cloud.gateway.event.RefreshRoutesEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * The Class GatewayRouteServiceImpl.
 */
@Service
@AllArgsConstructor
public class GatewayRouteServiceImpl implements GatewayRouteService {

	/** The application event publisher. */
	private final ApplicationEventPublisher applicationEventPublisher;

	/**
	 * Refresh routes.
	 */
	@Override
	public void refreshRoutes() {
		applicationEventPublisher.publishEvent(new RefreshRoutesEvent(this));
	}
}
