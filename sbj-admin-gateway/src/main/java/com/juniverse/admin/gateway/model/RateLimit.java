package com.juniverse.admin.gateway.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Rate limit of a route (token bucket).
 *
 * @author Java Universe
 */
@Entity
@Table(name = "rate_limit")
@Getter
@Setter
@NoArgsConstructor
public class RateLimit extends AuditableEntity {

	/** The id. */
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "rate_limit_id")
	private Long id;

	/** The route name. */
	@Column(name = "route_name", nullable = false)
	private String routeName;

	/** Tokens added to the bucket per second. */
	@Column(name = "replenish_rate", nullable = false)
	private int replenishRate;

	/** Maximum tokens the bucket can hold. */
	@Column(name = "burst_capacity", nullable = false)
	private int burstCapacity;

	/** Tokens per second of each authenticated identity (API key or JWT subject); null = no identity limit. */
	@Column(name = "identity_replenish_rate")
	private Integer identityReplenishRate;

	/** Bucket size of each authenticated identity; null = no identity limit. */
	@Column(name = "identity_burst_capacity")
	private Integer identityBurstCapacity;

	/** Requests per UTC day of each authenticated identity; null = no daily quota. */
	@Column(name = "daily_quota")
	private Long dailyQuota;

	/** Requests per UTC month of each authenticated identity; null = no monthly quota. */
	@Column(name = "monthly_quota")
	private Long monthlyQuota;

	/** Whether the limit is active. */
	@Column(name = "active", nullable = false)
	private boolean active = true;

}
