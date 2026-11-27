package com.juniverse.admin.gateway.listener;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.juniverse.admin.gateway.client.GatewayRefreshClient;
import com.juniverse.admin.gateway.event.RouteChangedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Asks the gateway to reload its routes once a route change is committed. A
 * failure is only logged: the change is already saved and the gateway will see
 * it the next time it reloads its routes.
 *
 * @author Java Universe
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class GatewayRefreshListener {

	/** The gateway refresh client. */
	private final GatewayRefreshClient gatewayRefreshClient;

	/**
	 * Handles a route change after the transaction commits.
	 *
	 * @param event the event
	 */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void onRouteChanged(RouteChangedEvent event) {
		try {
			gatewayRefreshClient.refreshRoutes();
		} catch (RuntimeException e) {
			log.warn("The route {} was {} but the gateway could not be asked to refresh its routes; "
					+ "it will see the change the next time it reloads them", event.getRouteId(),
					event.getChangeType(), e);
		}
	}

}
