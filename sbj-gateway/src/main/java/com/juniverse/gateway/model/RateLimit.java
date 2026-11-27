package com.juniverse.gateway.model;

import java.time.LocalDateTime;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Rate limit applied to a route (one route per project/service). The table is
 * maintained by the admin-gateway project; this project only reads it.
 *
 * @author Java Universe
 */
@Table("rate_limit")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RateLimit {

	/** The id. */
	@Id
	@Column("rate_limit_id")
	private Long id;

	/** The route name this limit applies to (matches {@code route.name}). */
	@Column("route_name")
	private String routeName;

	/** Tokens added to the bucket per second. */
	@Column("replenish_rate")
	private Integer replenishRate;

	/** Maximum tokens the bucket can hold (allowed burst). */
	@Column("burst_capacity")
	private Integer burstCapacity;

	/** Tokens per second added to the bucket of each authenticated identity (null = no identity limit). */
	@Column("identity_replenish_rate")
	private Integer identityReplenishRate;

	/** Bucket size of each authenticated identity (null = no identity limit). */
	@Column("identity_burst_capacity")
	private Integer identityBurstCapacity;

	/** Requests per UTC day of each authenticated identity (null = no daily quota). */
	@Column("daily_quota")
	private Long dailyQuota;

	/** Requests per UTC month of each authenticated identity (null = no monthly quota). */
	@Column("monthly_quota")
	private Long monthlyQuota;

	/** Whether the limit is currently active. */
	@Column("active")
	private Boolean active;

	/** The creation date and time. */
	@Column("creation_datetime")
	@CreatedDate
	private LocalDateTime creationDatetime;

	/** The last modification date and time. */
	@Column("modification_datetime")
	@LastModifiedDate
	private LocalDateTime modificationDatetime;

}
