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
 * A path (and the methods it accepts) a route exposes. The table is maintained by the admin-gateway
 * project; this project only reads it.
 *
 * @author Java Universe
 */
@Table("route_endpoint")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RouteEndpoint {

	/** The id. */
	@Id
	@Column("route_endpoint_id")
	private Long id;

	/** The route name (matches {@code route.name}). */
	@Column("route_name")
	private String routeName;

	/** The path, relative to the prefix of the route. */
	@Column("path")
	private String path;

	/** The accepted methods, comma separated; null or empty = every method. */
	@Column("methods")
	private String methods;

	/** Whether the endpoint is exposed. */
	@Column("enabled")
	private Boolean enabled;

	/** The order in which the endpoints of a route are matched. */
	@Column("position")
	private Integer position;

	/** Own authentication mode (NONE, API_KEY, JWT, API_KEY_OR_JWT); null = the one of the route. */
	@Column("auth_mode")
	private String authMode;

	/** Own limit per client IP: tokens per second; null = the limit of the route. */
	@Column("replenish_rate")
	private Integer replenishRate;

	/** Own limit per client IP: bucket size. */
	@Column("burst_capacity")
	private Integer burstCapacity;

	/** Own limit per API key / JWT subject: tokens per second; null = the limit of the route. */
	@Column("identity_replenish_rate")
	private Integer identityReplenishRate;

	/** Own limit per API key / JWT subject: bucket size. */
	@Column("identity_burst_capacity")
	private Integer identityBurstCapacity;

	/** Own daily quota of each API key / JWT subject; null = the one of the route. */
	@Column("daily_quota")
	private Long dailyQuota;

	/** Own monthly quota of each API key / JWT subject; null = the one of the route. */
	@Column("monthly_quota")
	private Long monthlyQuota;

	/** The creation date and time. */
	@Column("creation_datetime")
	@CreatedDate
	private LocalDateTime creationDatetime;

	/** The last modification date and time. */
	@Column("modification_datetime")
	@LastModifiedDate
	private LocalDateTime modificationDatetime;
}
