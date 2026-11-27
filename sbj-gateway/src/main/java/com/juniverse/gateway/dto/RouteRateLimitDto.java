package com.juniverse.gateway.dto;

/**
 * Rate limits of a route.
 *
 * @param client   the limit of each client IP (applied before authentication)
 * @param identity the limit of each authenticated identity (API key or JWT subject), or {@code null}
 *                 when the route has none
 * @param quota    the daily and monthly quota of each authenticated identity (never null)
 * @author Java Universe
 */
public record RouteRateLimitDto(RateLimitConfigDto client, RateLimitConfigDto identity, QuotaConfigDto quota) {
}
