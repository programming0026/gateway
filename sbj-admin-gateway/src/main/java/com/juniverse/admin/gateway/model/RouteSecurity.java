package com.juniverse.admin.gateway.model;

import com.juniverse.admin.gateway.enums.AuthMode;
import com.juniverse.admin.gateway.enums.JwtAlgorithm;

import jakarta.persistence.Column;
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
 * Authentication required by a route and the key used to verify its JWTs.
 *
 * @author Java Universe
 */
@Entity
@Table(name = "route_security")
@Getter
@Setter
@NoArgsConstructor
public class RouteSecurity extends AuditableEntity {

	/** The id. */
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "route_security_id")
	private Long id;

	/** The route name. */
	@Column(name = "route_name", nullable = false)
	private String routeName;

	/** The authentication mode. */
	@Enumerated(EnumType.STRING)
	@Column(name = "auth_mode", nullable = false)
	private AuthMode authMode;

	/** The JWT signature algorithm. */
	@Enumerated(EnumType.STRING)
	@Column(name = "jwt_algorithm")
	private JwtAlgorithm jwtAlgorithm;

	/** The HS256 secret or the RS256 PEM public key. */
	@Column(name = "jwt_key", columnDefinition = "TEXT")
	private String jwtKey;

	/** Whether the configuration is active. */
	@Column(name = "active", nullable = false)
	private boolean active = true;

}
