package com.juniverse.gateway.dto;

/**
 * Result of consuming a token from a rate limiter bucket.
 *
 * @param allowed         whether the request is allowed
 * @param remainingTokens tokens left in the bucket ({@code -1} if unknown)
 * @param config          the configuration that was applied
 * @author Java Universe
 */
public record RateLimitResultDto(boolean allowed, long remainingTokens, RateLimitConfigDto config) {

}
