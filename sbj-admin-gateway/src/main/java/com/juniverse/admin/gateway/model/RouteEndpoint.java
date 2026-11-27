package com.juniverse.admin.gateway.model;

import jakarta.persistence.Column;
import com.juniverse.admin.gateway.enums.AuthMode;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A path (and the methods it accepts) a route exposes. The public path is the prefix of the route
 * followed by the path of the endpoint.
 *
 * @author Java Universe
 */
@Entity
@Table(name = "route_endpoint")
@Getter
@Setter
@NoArgsConstructor
public class RouteEndpoint extends AuditableEntity {

	/** The id. */
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "route_endpoint_id")
	private Long id;

	/** The name of the route it belongs to. */
	@Column(name = "route_name", nullable = false)
	private String routeName;

	/** The path, relative to the prefix of the route. */
	@Column(name = "path", nullable = false)
	private String path;

	/** The accepted methods, comma separated; null = every method. */
	@Column(name = "methods")
	private String methods;

	/** Whether the endpoint is exposed. */
	@Column(name = "enabled", nullable = false)
	private boolean enabled = true;

	/** Own authentication mode; null = the one of the route. */
	@Enumerated(EnumType.STRING)
	@Column(name = "auth_mode")
	private AuthMode authMode;

	/** Own limit per client IP: requests per second; null = the limit of the route. */
	@Column(name = "replenish_rate")
	private Integer replenishRate;

	/** Own limit per client IP: bucket size. */
	@Column(name = "burst_capacity")
	private Integer burstCapacity;

	/** Own limit per API key / JWT subject: requests per second. */
	@Column(name = "identity_replenish_rate")
	private Integer identityReplenishRate;

	/** Own limit per API key / JWT subject: bucket size. */
	@Column(name = "identity_burst_capacity")
	private Integer identityBurstCapacity;

	/** Own daily quota of each API key / JWT subject. */
	@Column(name = "daily_quota")
	private Long dailyQuota;

	/** Own monthly quota of each API key / JWT subject. */
	@Column(name = "monthly_quota")
	private Long monthlyQuota;

	/** The order in which the endpoints of a route are matched. */
	@Column(name = "position", nullable = false)
	private int position;
}
