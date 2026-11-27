package com.juniverse.gateway.dto;

/**
 * Token bucket configuration of a route.
 *
 * @param replenishRate tokens added to the bucket per second
 * @param burstCapacity maximum tokens the bucket can hold
 * @author Java Universe
 */
public record RateLimitConfigDto(int replenishRate, int burstCapacity) {

}
