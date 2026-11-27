package com.juniverse.admin.gateway.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Positive;

/**
 * The limits an endpoint sets for itself. Every part left empty keeps using the limit of the route (and
 * its buckets): a part that is set gets its own buckets, so a busy endpoint does not use up the limit
 * of the others.
 *
 * @param replenishRate         requests per second of each client IP on this endpoint
 * @param burstCapacity         largest burst of each client IP on this endpoint
 * @param identityReplenishRate requests per second of each API key / JWT subject on this endpoint
 * @param identityBurstCapacity largest burst of each API key / JWT subject on this endpoint
 * @param dailyQuota            requests per UTC day of each API key / JWT subject on this endpoint
 * @param monthlyQuota          requests per UTC month of each API key / JWT subject on this endpoint
 * @author Java Universe
 */
@Schema(description = "Limits an endpoint sets for itself instead of using the ones of its route. Empty = the route's")
public record EndpointLimitsDto(
		@Schema(description = "Requests per second of each client IP on this endpoint. Set it with burstCapacity", example = "100")
		@Positive Integer replenishRate,
		@Schema(description = "Largest burst of each client IP on this endpoint. Set it with replenishRate", example = "200")
		@Positive Integer burstCapacity,
		@Schema(description = "Requests per second of each authenticated caller on this endpoint. Set it with identityBurstCapacity", example = "20")
		@Positive Integer identityReplenishRate,
		@Schema(description = "Largest burst of each authenticated caller on this endpoint. Set it with identityReplenishRate", example = "40")
		@Positive Integer identityBurstCapacity,
		@Schema(description = "Requests per UTC day of each authenticated caller on this endpoint", example = "10000")
		@Positive Long dailyQuota,
		@Schema(description = "Requests per UTC month of each authenticated caller on this endpoint", example = "200000")
		@Positive Long monthlyQuota) {

	/**
	 * Both values of a limit must be set, or neither.
	 *
	 * @return true when each limit is complete or absent
	 */
	@JsonIgnore
	@Schema(hidden = true)
	@AssertTrue(message = "each limit needs its two values (rate and burst), or neither")
	public boolean isLimitsConsistent() {
		return (replenishRate == null) == (burstCapacity == null)
				&& (identityReplenishRate == null) == (identityBurstCapacity == null);
	}

	/**
	 * Tells whether nothing is set.
	 *
	 * @return true when the endpoint uses the limits of its route
	 */
	@JsonIgnore
	@Schema(hidden = true)
	public boolean isEmpty() {
		return replenishRate == null && burstCapacity == null && identityReplenishRate == null
				&& identityBurstCapacity == null && dailyQuota == null && monthlyQuota == null;
	}
}
