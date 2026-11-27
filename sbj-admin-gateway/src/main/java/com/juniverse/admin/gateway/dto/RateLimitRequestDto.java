package com.juniverse.admin.gateway.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Data to create or update the rate limit of a route.
 *
 * @param routeName             the route
 * @param replenishRate         tokens added per second
 * @param burstCapacity         maximum bucket size
 * @param identityReplenishRate tokens per second of each API key / JWT subject (null = none)
 * @param identityBurstCapacity bucket size of each API key / JWT subject (null = none)
 * @param dailyQuota            requests per UTC day of each API key / JWT subject (null = none)
 * @param monthlyQuota          requests per UTC month of each API key / JWT subject (null = none)
 * @param active                whether the limit is active
 * @author Java Universe
 */
@Schema(description = "Data to create or update the rate limit of a route (token bucket, per client IP and optionally per authenticated caller)")
public record RateLimitRequestDto(
		@Schema(description = "Route the limit applies to. A route can only have one rate limit", example = "project-a")
		@NotBlank @Size(max = 100) String routeName,
		@Schema(description = "Requests per second added to each client bucket", example = "5")
		@NotNull @Positive Integer replenishRate,
		@Schema(description = "Maximum bucket size: the largest burst a client can send", example = "10")
		@NotNull @Positive Integer burstCapacity,
		@Schema(description = "Requests per second added to the bucket of each authenticated caller (API key or JWT subject). It is applied after the authentication, so callers behind the same IP do not share a limit. Set it together with identityBurstCapacity; empty = no identity limit",
				example = "50")
		@Positive Integer identityReplenishRate,
		@Schema(description = "Maximum bucket size of each authenticated caller. Set it together with identityReplenishRate",
				example = "100")
		@Positive Integer identityBurstCapacity,
		@Schema(description = "Requests each authenticated caller (API key or JWT subject) may make per UTC day on this route. Unlike the rate limit, which smooths the traffic, a quota caps the total of the period. Empty = no daily quota",
				example = "10000")
		@Positive Long dailyQuota,
		@Schema(description = "Requests each authenticated caller may make per UTC month on this route. Empty = no monthly quota",
				example = "200000")
		@Positive Long monthlyQuota,
		@Schema(description = "Whether the limit is active. Defaults to true on create and keeps the current value on update",
				example = "true")
		Boolean active) {

	/**
	 * Both identity values must be set, or neither.
	 *
	 * @return true when the identity limit is complete or absent
	 */
	@Schema(hidden = true)
	@AssertTrue(message = "identityReplenishRate and identityBurstCapacity must be set together")
	public boolean isIdentityLimitConsistent() {
		return (identityReplenishRate == null) == (identityBurstCapacity == null);
	}
}
