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
 * A route of the gateway.
 *
 * @author Java Universe
 */
@Entity
@Table(name = "route")
@Getter
@Setter
@NoArgsConstructor
public class Route extends AuditableEntity {

	/** The id. */
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "route_id")
	private Long id;

	/** The unique route name. */
	@Column(name = "name", nullable = false)
	private String name;

	/** The path predicate. */
	@Column(name = "path", nullable = false)
	private String path;

	/** The target service URI. */
	@Column(name = "uri", nullable = false)
	private String uri;

	/** Path prefix of the endpoints of the route, e.g. /project-a (empty = none). */
	@Column(name = "prefix", nullable = false)
	private String prefix = "";

	/** Path added in front of the forwarded path, e.g. /api (empty = none). */
	@Column(name = "target_prefix", nullable = false)
	private String targetPrefix = "";

	/** Whether the gateway loads the route (a disabled route answers 404). */
	@Column(name = "enabled", nullable = false)
	private boolean enabled = true;

	/** Allowed HTTP methods, comma separated; null = every method. */
	@Column(name = "methods")
	private String methods;

	/** Number of leading path segments removed before forwarding. */
	@Column(name = "strip_prefix", nullable = false)
	private int stripPrefix;

	/** Response timeout of the target in milliseconds; null = the gateway default. */
	@Column(name = "response_timeout_ms")
	private Integer responseTimeoutMs;

	/** Retries of a failed GET/HEAD/OPTIONS request. */
	@Column(name = "retries", nullable = false)
	private int retries;

	/** Whether a circuit breaker protects the target. */
	@Column(name = "circuit_breaker_enabled", nullable = false)
	private boolean circuitBreakerEnabled;
}
