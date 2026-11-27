package com.juniverse.admin.gateway.dto;

import java.util.List;

/**
 * A route that had only a path and methods, expressed as a prefix and endpoints.
 *
 * @param prefix      the prefix, empty when none could be taken from the paths
 * @param stripPrefix the path segments removed before forwarding (kept as the route had them)
 * @param endpoints   the endpoints
 * @author Java Universe
 */
public record LegacyConversionDto(String prefix, int stripPrefix, List<RouteEndpointRequestDto> endpoints) {
}
