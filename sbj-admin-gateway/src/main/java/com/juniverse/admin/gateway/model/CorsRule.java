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
 * CORS policy of a route, or of every route when the route name is null. The lists are stored
 * comma separated.
 *
 * @author Java Universe
 */
@Entity
@Table(name = "cors_rule")
@Getter
@Setter
@NoArgsConstructor
public class CorsRule extends AuditableEntity {

	/** The id. */
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "cors_rule_id")
	private Long id;

	/** The route name; null = every route. */
	@Column(name = "route_name")
	private String routeName;

	/** Origins allowed to call the gateway from a browser ({@code *} = any). */
	@Column(name = "allowed_origins", nullable = false)
	private String allowedOrigins;

	/** HTTP methods a browser may use. */
	@Column(name = "allowed_methods", nullable = false)
	private String allowedMethods;

	/** Request headers a browser may send ({@code *} = any). */
	@Column(name = "allowed_headers", nullable = false)
	private String allowedHeaders;

	/** Response headers the browser may read; null = none. */
	@Column(name = "exposed_headers")
	private String exposedHeaders;

	/** Whether the browser may send credentials (cookies, Authorization). */
	@Column(name = "allow_credentials", nullable = false)
	private boolean allowCredentials;

	/** Seconds a browser may cache the answer of a preflight request. */
	@Column(name = "max_age_seconds", nullable = false)
	private int maxAgeSeconds = 3600;

	/** Whether the rule is active. */
	@Column(name = "active", nullable = false)
	private boolean active = true;
}
