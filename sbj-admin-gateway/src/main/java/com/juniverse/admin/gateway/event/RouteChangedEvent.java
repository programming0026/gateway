package com.juniverse.admin.gateway.event;

import com.juniverse.admin.gateway.enums.RouteChangeType;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Published when a route is created, updated or deleted. Listeners that need
 * the change to be visible in the database must handle it after the commit.
 *
 * @author Java Universe
 */
@Getter
@RequiredArgsConstructor
public final class RouteChangedEvent {

	/** The id of the route; null when the change is not to one route (a CORS rule, which the routes carry). */
	private final Long routeId;

	/** The kind of change. */
	private final RouteChangeType changeType;

}
