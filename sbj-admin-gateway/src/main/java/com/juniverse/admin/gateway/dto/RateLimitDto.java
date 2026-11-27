package com.juniverse.admin.gateway.dto;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The rate limit of a route.
 *
 * @param id                   the id
 * @param routeName            the route
 * @param replenishRate        tokens added per second
 * @param burstCapacity        maximum bucket size
 * @param identityReplenishRate tokens per second of each API key / JWT subject, or null
 * @param identityBurstCapacity bucket size of each API key / JWT subject, or null
 * @param dailyQuota            requests per UTC day of each API key / JWT subject, or null
 * @param monthlyQuota          requests per UTC month of each API key / JWT subject, or null
 * @param active               whether the limit is active
 * @param creationDatetime     when it was created (UTC)
 * @param modificationDatetime when it was last modified (UTC)
 * @author Java Universe
 */
@Schema(description = "The rate limit of a route")
public record RateLimitDto(
		@Schema(description = "Rate limit id", example = "1") Long id,
		@Schema(description = "Route the limit applies to", example = "project-a") String routeName,
		@Schema(description = "Requests per second added to each client bucket", example = "5") int replenishRate,
		@Schema(description = "Maximum bucket size", example = "10") int burstCapacity,
		@Schema(description = "Requests per second of each authenticated caller (API key or JWT subject); null = no identity limit",
				example = "50") Integer identityReplenishRate,
		@Schema(description = "Maximum bucket size of each authenticated caller; null = no identity limit",
				example = "100") Integer identityBurstCapacity,
		@Schema(description = "Requests per UTC day of each authenticated caller; null = no daily quota",
				example = "10000") Long dailyQuota,
		@Schema(description = "Requests per UTC month of each authenticated caller; null = no monthly quota",
				example = "200000") Long monthlyQuota,
		@Schema(description = "Whether the limit is active", example = "true") boolean active,
		@Schema(description = "Creation date and time (UTC)") Instant creationDatetime,
		@Schema(description = "Last modification date and time (UTC)") Instant modificationDatetime) {

}
